package com.hunter.system.block

import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import com.hunter.system.data.GameState
import com.hunter.system.data.PomodoroState
import com.hunter.system.data.Store
import com.hunter.system.link.LinkServer
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.Executors

/** Small helpers so the UI and boot receiver do not touch the service directly. */
object WebShield {
    @Volatile
    var active: Boolean = false

    fun permitted(ctx: Context): Boolean = try {
        VpnService.prepare(ctx) == null
    } catch (e: Exception) {
        false
    }

    fun start(ctx: Context) {
        try {
            ctx.startService(Intent(ctx, WebShieldService::class.java))
        } catch (e: Exception) {
            // Background start refused. It will start next time the app is opened.
        }
    }

    fun startIfPermitted(ctx: Context) {
        if (permitted(ctx)) start(ctx)
    }
}

/**
 * Website blocking without a remote server.
 *
 * Android sends every DNS lookup to a fake DNS server that lives inside this local VPN. For each
 * lookup we decide: if the site is on the blocked list and the Gate is closed, we answer
 * "no such domain". Otherwise we forward it to a real DNS server. Only DNS traffic enters the
 * tunnel, so browsing speed is not affected.
 */
class WebShieldService : VpnService() {

    private var tun: ParcelFileDescriptor? = null
    private var worker: Thread? = null
    @Volatile
    private var running = false
    private val pool = Executors.newFixedThreadPool(4)
    private val store by lazy { Store(this) }
    private val writeLock = Any()

    private var cfg: BlockConfig? = null
    private var state: GameState? = null
    private var pomo: PomodoroState? = null
    private var loadedAt = 0L

    private var webLast = 0L

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startTunnel()
        return START_STICKY
    }

    override fun onRevoke() {
        stopTunnel()
        stopSelf()
    }

    override fun onDestroy() {
        stopTunnel()
        pool.shutdownNow()
        super.onDestroy()
    }

    private fun startTunnel() {
        if (running) return
        val fd = try {
            Builder()
                .setSession("Hunter Web Shield")
                .addAddress(TUN_IP, 32)
                .addDnsServer(DNS_IP)
                .addRoute(DNS_IP, 32)
                .setMtu(1500)
                .setBlocking(true)
                .establish()
        } catch (e: Exception) {
            null
        } ?: return

        tun = fd
        running = true
        WebShield.active = true
        LinkServer.ensureStarted(this)
        worker = Thread { loop(fd) }.also {
            it.name = "web-shield"
            it.start()
        }
    }

    private fun stopTunnel() {
        running = false
        WebShield.active = false
        try {
            tun?.close()
        } catch (e: IOException) {
            // Already closed.
        }
        tun = null
    }

    private fun loop(fd: ParcelFileDescriptor) {
        val input = FileInputStream(fd.fileDescriptor)
        val output = FileOutputStream(fd.fileDescriptor)
        val buf = ByteArray(32767)
        while (running) {
            val n = try {
                input.read(buf)
            } catch (e: IOException) {
                break
            }
            if (n <= 0) continue
            try {
                handlePacket(buf.copyOf(n), output)
            } catch (e: Exception) {
                // A bad packet must never kill the shield.
            }
        }
        WebShield.active = false
    }

    private fun u16(b: ByteArray, i: Int): Int = ((b[i].toInt() and 0xFF) shl 8) or (b[i + 1].toInt() and 0xFF)

    private fun handlePacket(p: ByteArray, output: FileOutputStream) {
        if (p.size < 28) return
        if ((p[0].toInt() ushr 4) != 4) return
        val ihl = (p[0].toInt() and 0x0F) * 4
        if (p.size < ihl + 8 || (p[9].toInt() and 0xFF) != 17) return
        val srcPort = u16(p, ihl)
        val dstPort = u16(p, ihl + 2)
        if (dstPort != 53) return

        val udpLen = u16(p, ihl + 4)
        val end = minOf(p.size, ihl + udpLen)
        if (end <= ihl + 8 + 12) return
        val dns = p.copyOfRange(ihl + 8, end)

        val q = parseQuestion(dns) ?: return
        val srcIp = p.copyOfRange(12, 16)
        val dstIp = p.copyOfRange(16, 20)

        if (shouldBlock(q.name)) {
            val reply = nxdomain(dns, q.endOffset)
            writePacket(output, dstIp, srcIp, dstPort, srcPort, reply)
        } else {
            pool.execute {
                val reply = forward(dns)
                if (reply != null) writePacket(output, dstIp, srcIp, dstPort, srcPort, reply)
            }
        }
    }

    private class Question(val name: String, val endOffset: Int)

    private fun parseQuestion(dns: ByteArray): Question? {
        var pos = 12
        val sb = StringBuilder()
        while (true) {
            if (pos >= dns.size) return null
            val len = dns[pos].toInt() and 0xFF
            if (len == 0) {
                pos += 1
                break
            }
            if (len and 0xC0 != 0) return null
            if (pos + 1 + len > dns.size) return null
            if (sb.isNotEmpty()) sb.append('.')
            for (k in 1..len) sb.append((dns[pos + k].toInt() and 0xFF).toChar())
            pos += 1 + len
        }
        if (pos + 4 > dns.size) return null
        return Question(sb.toString().lowercase(), pos + 4)
    }

    private fun refresh() {
        val t = SystemClock.elapsedRealtime()
        if (cfg == null || t - loadedAt > 2000) {
            cfg = BlockStore.load(this)
            state = store.load(System.currentTimeMillis(), LocalDate.now())
            pomo = store.loadPomo()
            loadedAt = t
        }
    }

    private fun matches(name: String, domain: String) = name == domain || name.endsWith(".$domain")

    private fun shouldBlock(name: String): Boolean {
        // Block encrypted-DNS providers so browsers fall back to this filter.
        if (DOH_HOSTS.any { matches(name, it) }) return true

        refresh()
        val c = cfg ?: return false
        if (c.blockedSites.none { matches(name, it) }) return false

        val verdict = BlockPolicy.check(
            c, state ?: return false, pomo, LocalDateTime.now(), BlockStore.usedMs(this)
        )
        if (verdict is BlockPolicy.Verdict.Allow) {
            // Count web time: a lookup within a minute of the last one keeps the session going.
            val now = SystemClock.elapsedRealtime()
            val gap = if (webLast == 0L) 0L else now - webLast
            BlockStore.addUsed(this, if (gap in 1..60_000) gap else 5_000L)
            webLast = now
            return false
        }
        return true
    }

    private fun nxdomain(query: ByteArray, qEnd: Int): ByteArray {
        val out = query.copyOf(qEnd)
        val rd = out[2].toInt() and 0x01
        out[2] = (0x80 or rd).toByte()
        out[3] = 0x83.toByte()
        out[6] = 0; out[7] = 0
        out[8] = 0; out[9] = 0
        out[10] = 0; out[11] = 0
        return out
    }

    private fun forward(query: ByteArray): ByteArray? {
        for (server in UPSTREAMS) {
            try {
                val s = DatagramSocket()
                try {
                    protect(s)
                    s.soTimeout = 3000
                    s.connect(InetSocketAddress(server, 53))
                    s.send(DatagramPacket(query, query.size))
                    val r = ByteArray(4096)
                    val dp = DatagramPacket(r, r.size)
                    s.receive(dp)
                    return r.copyOf(dp.length)
                } finally {
                    s.close()
                }
            } catch (e: Exception) {
                // Try the next upstream server.
            }
        }
        return null
    }

    private fun checksum(b: ByteArray, len: Int): Int {
        var sum = 0
        var i = 0
        while (i + 1 < len) {
            sum += u16(b, i)
            i += 2
        }
        while (sum ushr 16 != 0) sum = (sum and 0xFFFF) + (sum ushr 16)
        return sum.inv() and 0xFFFF
    }

    private fun writePacket(
        out: FileOutputStream,
        srcIp: ByteArray,
        dstIp: ByteArray,
        srcPort: Int,
        dstPort: Int,
        payload: ByteArray
    ) {
        val total = 20 + 8 + payload.size
        val pk = ByteArray(total)
        pk[0] = 0x45
        pk[2] = (total ushr 8).toByte()
        pk[3] = total.toByte()
        pk[6] = 0x40
        pk[8] = 64
        pk[9] = 17
        System.arraycopy(srcIp, 0, pk, 12, 4)
        System.arraycopy(dstIp, 0, pk, 16, 4)
        val ck = checksum(pk, 20)
        pk[10] = (ck ushr 8).toByte()
        pk[11] = ck.toByte()
        pk[20] = (srcPort ushr 8).toByte()
        pk[21] = srcPort.toByte()
        pk[22] = (dstPort ushr 8).toByte()
        pk[23] = dstPort.toByte()
        val udpLen = 8 + payload.size
        pk[24] = (udpLen ushr 8).toByte()
        pk[25] = udpLen.toByte()
        System.arraycopy(payload, 0, pk, 28, payload.size)
        synchronized(writeLock) {
            try {
                out.write(pk)
            } catch (e: IOException) {
                // Tunnel closed.
            }
        }
    }

    companion object {
        private const val TUN_IP = "10.99.0.1"
        private const val DNS_IP = "10.99.0.2"
        private val UPSTREAMS = listOf("1.1.1.1", "8.8.8.8")

        /** Hosts of public encrypted-DNS (DoH) services that would let a browser skip the filter. */
        private val DOH_HOSTS = listOf(
            "dns.google", "dns.google.com", "cloudflare-dns.com", "one.one.one.one",
            "dns.quad9.net", "doh.opendns.com", "dns.nextdns.io", "doh.cleanbrowsing.org",
            "dns.adguard.com", "dns.adguard-dns.com", "mozilla.cloudflare-dns.com",
            "doh.dns.sb", "doh.li", "dns.controld.com"
        )
    }
}
