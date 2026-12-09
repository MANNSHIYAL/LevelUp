package com.hunter.system.link

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.concurrent.Executors
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.abs

/*
 * The phone <-> desktop link. Pure Kotlin on purpose (no Android classes), so the exact same code
 * can be compiled and tested on a PC.
 *
 * Security model
 *  - Pairing: the phone shows a 6 digit code. The desktop proves it knows the code with an HMAC;
 *    the code is never sent. Both sides then derive a 256-bit secret from code + two nonces.
 *  - Every later request is signed: HMAC-SHA256(secret, METHOD \n PATH \n TS \n NONCE \n SHA256(body)).
 *    Timestamps must be within 5 minutes and nonces cannot repeat, so captured requests cannot be replayed.
 *  - Once paired, the phone refuses new pairing. Un-pairing needs the desktop, or the emergency unlock
 *    (72 hour wait).
 */

object LinkProtocol {
    const val PORT = 8765
    const val APP_ID = "hunter-system"
    const val APP_VERSION = "0.7.0"
    const val MAX_SKEW_MS = 5 * 60_000L
    const val PAIRING_WINDOW_MS = 5 * 60_000L
    const val MAX_PAIR_ATTEMPTS = 5
    const val EMERGENCY_WAIT_MS = 72 * 3_600_000L
}

object LinkCrypto {
    private val rng = SecureRandom()

    fun hmac(key: ByteArray, data: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        return mac.doFinal(data)
    }

    fun hmacHex(key: ByteArray, text: String): String = hex(hmac(key, text.toByteArray(Charsets.UTF_8)))

    fun hex(b: ByteArray): String {
        val sb = StringBuilder(b.size * 2)
        for (x in b) {
            val v = x.toInt() and 0xFF
            sb.append("0123456789abcdef"[v ushr 4]).append("0123456789abcdef"[v and 0x0F])
        }
        return sb.toString()
    }

    fun sha256Hex(b: ByteArray): String = hex(MessageDigest.getInstance("SHA-256").digest(b))

    fun constantTimeEquals(a: String, b: String): Boolean =
        MessageDigest.isEqual(a.toByteArray(Charsets.UTF_8), b.toByteArray(Charsets.UTF_8))

    fun randomBytes(n: Int): ByteArray = ByteArray(n).also { rng.nextBytes(it) }

    fun randomCode(): String = "%06d".format(rng.nextInt(1_000_000))

    fun b64(b: ByteArray): String = Base64.getEncoder().encodeToString(b)

    fun canonical(method: String, path: String, ts: String, nonce: String, body: ByteArray): String =
        "$method\n$path\n$ts\n$nonce\n${sha256Hex(body)}"
}

class HttpRequest(
    val method: String,
    val path: String,
    val headers: Map<String, String>,
    val body: ByteArray
)

class HttpResponse(val status: Int, val body: String)

object HttpIO {
    private const val MAX_HEAD = 16 * 1024
    private const val MAX_BODY = 256 * 1024

    fun read(input: InputStream): HttpRequest? {
        val head = ByteArrayOutputStream()
        var last4 = 0
        while (true) {
            val b = input.read()
            if (b < 0) return null
            head.write(b)
            last4 = (last4 shl 8) or b
            if (last4 == 0x0D0A0D0A) break
            if (head.size() > MAX_HEAD) return null
        }
        val lines = head.toString("ISO-8859-1").split("\r\n")
        val parts = lines[0].split(" ")
        if (parts.size < 3) return null

        val headers = HashMap<String, String>()
        for (l in lines.drop(1)) {
            val k = l.indexOf(':')
            if (k > 0) headers[l.substring(0, k).trim().lowercase()] = l.substring(k + 1).trim()
        }
        val len = headers["content-length"]?.toIntOrNull() ?: 0
        if (len < 0 || len > MAX_BODY) return null
        val body = ByteArray(len)
        var off = 0
        while (off < len) {
            val n = input.read(body, off, len - off)
            if (n < 0) return null
            off += n
        }
        return HttpRequest(parts[0].uppercase(), parts[1].substringBefore('?'), headers, body)
    }

    fun write(out: OutputStream, r: HttpResponse) {
        val reason = when (r.status) {
            200 -> "OK"
            400 -> "Bad Request"
            401 -> "Unauthorized"
            403 -> "Forbidden"
            404 -> "Not Found"
            409 -> "Conflict"
            429 -> "Too Many Requests"
            else -> "Error"
        }
        val body = r.body.toByteArray(Charsets.UTF_8)
        val head = "HTTP/1.1 ${r.status} $reason\r\n" +
            "Content-Type: application/json; charset=utf-8\r\n" +
            "Content-Length: ${body.size}\r\n" +
            "Cache-Control: no-store\r\n" +
            "Connection: close\r\n\r\n"
        out.write(head.toByteArray(Charsets.ISO_8859_1))
        out.write(body)
        out.flush()
    }
}

/** Where the pairing secret and emergency timer are kept. Android uses SharedPreferences. */
interface LinkVault {
    fun secret(): ByteArray?
    fun pcName(): String
    fun setSecret(secret: ByteArray?, pcName: String)
    fun emergencyUnlockAt(): Long
    fun setEmergencyUnlockAt(ms: Long)
}

/** What the link can read and change on the phone. */
interface LinkBackend {
    fun statusJson(): String

    /** Returns null on success, or a short error message. */
    fun applyConfig(cfg: Map<String, Any?>): String?
    fun onPaired(pcName: String)
    fun onUnpaired()
}

/** The 6 digit code shown on the phone while it is waiting to be paired. */
class PairingSession(private val now: () -> Long) {
    private var code: String? = null
    private var expiresAt = 0L
    private var attempts = 0

    @Synchronized
    fun open(): String {
        val c = LinkCrypto.randomCode()
        code = c
        expiresAt = now() + LinkProtocol.PAIRING_WINDOW_MS
        attempts = 0
        return c
    }

    @Synchronized
    fun close() {
        code = null
        expiresAt = 0L
        attempts = 0
    }

    @Synchronized
    fun isOpen(): Boolean = code != null && now() < expiresAt

    /** The live code and when it expires, or null. */
    @Synchronized
    fun snapshot(): Pair<String, Long>? {
        val c = code ?: return null
        return if (now() < expiresAt) Pair(c, expiresAt) else null
    }

    /** Returns the code if the proof is right. Five wrong tries close the session. */
    @Synchronized
    fun verify(cn: String, proof: String): String? {
        val c = code ?: return null
        if (now() >= expiresAt) return null
        val expected = LinkCrypto.hmacHex(c.toByteArray(Charsets.UTF_8), "pair|$cn")
        if (LinkCrypto.constantTimeEquals(expected, proof)) return c
        attempts++
        if (attempts >= LinkProtocol.MAX_PAIR_ATTEMPTS) close()
        return null
    }
}

class LinkRouter(
    private val vault: LinkVault,
    private val backend: LinkBackend,
    private val now: () -> Long = { System.currentTimeMillis() }
) {
    val pairing = PairingSession(now)

    private val seenNonces = object : LinkedHashMap<String, Long>(512, 0.75f, false) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>?): Boolean = size > 500
    }

    /** Completes an emergency unlock once its wait is over. Safe to call as often as you like. */
    fun tick() {
        val at = vault.emergencyUnlockAt()
        if (at > 0 && now() >= at) {
            vault.setSecret(null, "")
            vault.setEmergencyUnlockAt(0)
            backend.onUnpaired()
        }
    }

    fun handle(req: HttpRequest): HttpResponse = try {
        route(req)
    } catch (e: Exception) {
        error(500, "server error")
    }

    private fun route(req: HttpRequest): HttpResponse {
        tick()
        if (req.method == "GET" && req.path == "/ping") return ping()
        if (req.method == "POST" && req.path == "/pair") return pair(req)

        authenticate(req)?.let { return it }
        return when {
            req.method == "GET" && req.path == "/status" -> HttpResponse(200, backend.statusJson())
            req.method == "POST" && req.path == "/config" -> config(req)
            req.method == "POST" && req.path == "/unpair" -> {
                vault.setSecret(null, "")
                vault.setEmergencyUnlockAt(0)
                backend.onUnpaired()
                ok()
            }
            req.method == "POST" && req.path == "/emergency/cancel" -> {
                vault.setEmergencyUnlockAt(0)
                ok()
            }
            else -> error(404, "not found")
        }
    }

    private fun ping(): HttpResponse = HttpResponse(
        200,
        "{\"app\":\"${LinkProtocol.APP_ID}\",\"version\":\"${LinkProtocol.APP_VERSION}\"," +
            "\"paired\":${vault.secret() != null},\"pairing\":${pairing.isOpen()},\"serverTime\":${now()}}"
    )

    private fun pair(req: HttpRequest): HttpResponse {
        if (vault.secret() != null) return error(409, "already paired")
        if (!pairing.isOpen()) return error(403, "pairing is closed. Open the setup screen on the phone")

        val json = try {
            MiniJson.parse(String(req.body, Charsets.UTF_8))
        } catch (e: MiniJson.JsonError) {
            return error(400, "bad json")
        }
        val m = json as? Map<*, *> ?: return error(400, "bad json")
        val cn = m["cn"] as? String ?: return error(400, "missing cn")
        val proof = m["proof"] as? String ?: return error(400, "missing proof")
        val name = cleanName(m["name"] as? String)
        if (!CN_RE.matches(cn)) return error(400, "bad cn")

        val code = pairing.verify(cn, proof)
            ?: return if (pairing.isOpen()) error(403, "wrong code") else error(429, "too many wrong codes. Open a new code on the phone")

        val sn = LinkCrypto.randomBytes(16)
        val snB64 = LinkCrypto.b64(sn)
        val codeBytes = code.toByteArray(Charsets.UTF_8)
        val secret = LinkCrypto.hmac(codeBytes, "secret|$cn|$snB64".toByteArray(Charsets.UTF_8))
        val okProof = LinkCrypto.hmacHex(codeBytes, "ok|$cn|$snB64")

        vault.setSecret(secret, name)
        pairing.close()
        backend.onPaired(name)
        return HttpResponse(200, "{\"sn\":\"$snB64\",\"ok\":\"$okProof\"}")
    }

    private fun authenticate(req: HttpRequest): HttpResponse? {
        val secret = vault.secret() ?: return error(401, "not paired")
        val ts = req.headers["x-hunter-ts"] ?: return error(401, "missing timestamp")
        val nonce = req.headers["x-hunter-nonce"] ?: return error(401, "missing nonce")
        val sig = req.headers["x-hunter-sig"] ?: return error(401, "missing signature")

        val t = ts.toLongOrNull() ?: return error(401, "bad timestamp")
        if (abs(now() - t) > LinkProtocol.MAX_SKEW_MS) return error(401, "clock mismatch. Fix the time on the phone or PC")
        if (nonce.length !in 8..64) return error(401, "bad nonce")

        val expected = LinkCrypto.hmacHex(secret, LinkCrypto.canonical(req.method, req.path, ts, nonce, req.body))
        if (!LinkCrypto.constantTimeEquals(expected, sig.lowercase())) return error(401, "bad signature")

        synchronized(seenNonces) {
            if (seenNonces.containsKey(nonce)) return error(401, "replayed request")
            seenNonces[nonce] = t
        }
        return null
    }

    private fun config(req: HttpRequest): HttpResponse {
        val json = try {
            MiniJson.parse(String(req.body, Charsets.UTF_8))
        } catch (e: MiniJson.JsonError) {
            return error(400, "bad json")
        }
        val m = json as? Map<*, *> ?: return error(400, "bad json")
        val clean = HashMap<String, Any?>()
        for ((k, v) in m) if (k is String) clean[k] = v
        val problem = backend.applyConfig(clean)
        return if (problem != null) error(400, problem) else HttpResponse(200, backend.statusJson())
    }

    private fun cleanName(raw: String?): String {
        val s = (raw ?: "PC").filter { it.isLetterOrDigit() || it in " -_." }.trim()
        return if (s.isEmpty()) "PC" else s.take(40)
    }

    private fun ok() = HttpResponse(200, "{\"ok\":true}")

    private fun error(status: Int, msg: String): HttpResponse {
        val safe = msg.replace("\\", "\\\\").replace("\"", "\\\"")
        return HttpResponse(status, "{\"error\":\"$safe\"}")
    }

    companion object {
        private val CN_RE = Regex("^[A-Za-z0-9+/=]{8,64}$")
    }
}

/** A very small blocking HTTP server. One short request per connection. */
class LinkHttpServer(private val port: Int, private val router: LinkRouter) {
    @Volatile
    var running = false
        private set
    private var socket: ServerSocket? = null
    private val pool = Executors.newFixedThreadPool(4)

    /** Starts listening. Returns false if the port could not be opened. */
    fun start(): Boolean {
        if (running) return true
        val s = try {
            ServerSocket().apply {
                reuseAddress = true
                bind(InetSocketAddress(port), 20)
            }
        } catch (e: Exception) {
            return false
        }
        socket = s
        running = true
        Thread {
            while (running) {
                val c = try {
                    s.accept()
                } catch (e: Exception) {
                    break
                }
                try {
                    pool.execute { serve(c) }
                } catch (e: Exception) {
                    try { c.close() } catch (_: Exception) {}
                }
            }
            running = false
        }.also {
            it.name = "hunter-link"
            it.isDaemon = true
            it.start()
        }
        return true
    }

    fun stop() {
        running = false
        try { socket?.close() } catch (_: Exception) {}
        pool.shutdownNow()
    }

    private fun serve(c: Socket) {
        try {
            c.soTimeout = 5000
            val req = HttpIO.read(c.getInputStream())
            val resp = if (req == null) HttpResponse(400, "{\"error\":\"bad request\"}") else router.handle(req)
            HttpIO.write(c.getOutputStream(), resp)
        } catch (e: Exception) {
            // Client went away or sent garbage. Nothing to do.
        } finally {
            try { c.close() } catch (_: Exception) {}
        }
    }
}
