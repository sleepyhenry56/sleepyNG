package com.example.data

import android.util.Base64
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

object VpnConfigParser {

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    /**
     * Parses a single raw configuration URL or string into a VpnConfiguration object
     */
    fun parse(rawUrl: String): VpnConfiguration? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return null

        try {
            if (trimmed.startsWith("vmess://", ignoreCase = true)) {
                return parseVmess(trimmed)
            } else if (trimmed.startsWith("vless://", ignoreCase = true)) {
                return parseUri(trimmed, "VLESS")
            } else if (trimmed.startsWith("trojan://", ignoreCase = true)) {
                return parseUri(trimmed, "Trojan")
            } else if (trimmed.startsWith("ss://", ignoreCase = true)) {
                return parseShadowsocks(trimmed)
            } else if (trimmed.startsWith("socks://", ignoreCase = true)) {
                return parseUri(trimmed, "SOCKS")
            } else if (trimmed.startsWith("http://", ignoreCase = true) && !trimmed.startsWith("http://", ignoreCase = true)) {
                // Ignore general subscription links, parse direct proxy configs if formatted
                return parseUri(trimmed, "HTTP Proxy")
            } else if (trimmed.startsWith("socks5://", ignoreCase = true)) {
                return parseUri(trimmed, "SOCKS")
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return null
    }

    /**
     * Decodes a subscription content which may contain multiple configurations
     * (often separated by line breaks, and sometimes the whole subscription is base64 encoded)
     */
    fun parseSubscriptionContent(content: String): List<VpnConfiguration> {
        var rawContent = content.trim()
        if (rawContent.isEmpty()) return emptyList()

        // Detect and decode base64 subscription
        try {
            val decodedBytes = Base64.decode(rawContent, Base64.DEFAULT)
            rawContent = String(decodedBytes, StandardCharsets.UTF_8).trim()
        } catch (e: Exception) {
            // Not base64 encoded, or failed to decode; treat as plain text list
        }

        val lines = rawContent.split(Regex("[\\r\\n]+"))
        val configs = mutableListOf<VpnConfiguration>()
        for (line in lines) {
            val parsed = parse(line)
            if (parsed != null) {
                configs.add(parsed)
            }
        }
        return configs
    }

    private fun parseVmess(url: String): VpnConfiguration? {
        val rawBase64 = url.substring("vmess://".length)
        val decodedJson = try {
            val bytes = Base64.decode(rawBase64, Base64.DEFAULT)
            String(bytes, StandardCharsets.UTF_8)
        } catch (e: Exception) {
            return null
        }

        return try {
            // VMess JSON formats typically used in clients (v2rayNG, etc.)
            // { "v": "2", "ps": "name", "add": "host", "port": 443, "id": "uuid", "aid": "0", "scy": "auto", "net": "ws", "type": "none", "host": "", "path": "", "tls": "tls", "sni": "" }
            @Suppress("UNCHECKED_CAST")
            val adapter = moshi.adapter(Map::class.java)
            val map = adapter.fromJson(decodedJson) as? Map<String, Any> ?: return null

            val name = (map["ps"] as? String) ?: "VMESS Server"
            val address = (map["add"] as? String) ?: "127.0.0.1"
            val port = when (val p = map["port"]) {
                is Number -> p.toInt()
                is String -> p.toIntOrNull() ?: 443
                else -> 443
            }
            val id = (map["id"] as? String) ?: ""
            val security = (map["tls"] as? String) ?: "none"
            val network = (map["net"] as? String) ?: "tcp"
            val path = (map["path"] as? String) ?: ""
            val sni = (map["sni"] as? String) ?: ""

            VpnConfiguration(
                name = name,
                type = "VMESS",
                address = address,
                port = port,
                configId = id,
                security = security,
                network = network,
                path = path,
                sni = sni,
                country = getCountryFromLabel(name),
                rawConfigUrl = url
            )
        } catch (e: Exception) {
            // Fallback parsing if JSON isn't standard Map
            VpnConfiguration(
                name = "VMESS Decoded",
                type = "VMESS",
                address = "Server",
                port = 443,
                rawConfigUrl = url
            )
        }
    }

    private fun parseShadowsocks(url: String): VpnConfiguration? {
        // ss://method:password@hostname:port#tag
        // Or ss://base64_encoded_credentials@hostname:port#tag
        try {
            val cleanUrl = url.substring("ss://".length)
            val parts = cleanUrl.split("#", limit = 2)
            val label = if (parts.size == 2) URLDecoder.decode(parts[1], "UTF-8") else "Shadowsocks Server"
            val rest = parts[0]

            val atSplit = rest.split("@", limit = 2)
            if (atSplit.size == 2) {
                // credentials@host:port
                val credentials = atSplit[0]
                val hostPort = atSplit[1].split(":", limit = 2)
                val host = hostPort[0]
                val port = if (hostPort.size == 2) hostPort[1].toIntOrNull() ?: 8388 else 8388

                return VpnConfiguration(
                    name = label,
                    type = "Shadowsocks",
                    address = host,
                    port = port,
                    configId = credentials, // stores encryption method & password
                    country = getCountryFromLabel(label),
                    rawConfigUrl = url
                )
            } else {
                // Maybe credentials are wholly base64 encoded
                // try to decode rest up to the host:port
                // This is a common legacy/modern Shadowsocks URL format
                return VpnConfiguration(
                    name = label,
                    type = "Shadowsocks",
                    address = "Decrypted Link",
                    port = 8388,
                    rawConfigUrl = url
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return null
    }

    private fun parseUri(url: String, type: String): VpnConfiguration? {
        // proto://id@host:port?param1=value1#tag
        try {
            val protocolPrefix = when (type.lowercase()) {
                "vless" -> "vless://"
                "trojan" -> "trojan://"
                "socks" -> "socks://"
                "socks5" -> "socks5://"
                "http" -> "http://"
                else -> ""
            }
            if (protocolPrefix.isEmpty()) return null

            var rest = url.substring(protocolPrefix.length)
            val parts = rest.split("#", limit = 2)
            val label = if (parts.size == 2) URLDecoder.decode(parts[1], "UTF-8") else "$type Server"
            val credentialsAndParams = parts[0]

            val atSplit = credentialsAndParams.split("@", limit = 2)
            val credentials = if (atSplit.size == 2) atSplit[0] else ""
            val serverAndParams = if (atSplit.size == 2) atSplit[1] else atSplit[0]

            val paramSplit = serverAndParams.split("?", limit = 2)
            val hostAndPort = paramSplit[0].split(":", limit = 2)
            val host = hostAndPort[0]
            val port = if (hostAndPort.size == 2) hostAndPort[1].toIntOrNull() ?: 443 else 443

            var security = "none"
            var network = "tcp"
            var path = ""
            var sni = ""

            if (paramSplit.size == 2) {
                val params = paramSplit[1].split("&")
                for (param in params) {
                    val kv = param.split("=", limit = 2)
                    if (kv.size == 2) {
                        val key = kv[0].lowercase()
                        val value = URLDecoder.decode(kv[1], "UTF-8")
                        when (key) {
                            "security" -> security = value
                            "type" -> network = value
                            "path" -> path = value
                            "sni" -> sni = value
                        }
                    }
                }
            }

            return VpnConfiguration(
                name = label,
                type = type,
                address = host,
                port = port,
                configId = credentials,
                security = security,
                network = network,
                path = path,
                sni = sni,
                country = getCountryFromLabel(label),
                rawConfigUrl = url
            )
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return null
    }

    /**
     * Extracts country name from string tag/label (heuristics for neat sort/organization)
     */
    fun getCountryFromLabel(label: String): String {
        val uppercase = label.uppercase()
        return when {
            uppercase.contains("US") || uppercase.contains("UNITED STATES") || uppercase.contains("AMERICA") -> "United States"
            uppercase.contains("JP") || uppercase.contains("JAPAN") || uppercase.contains("TOKYO") -> "Japan"
            uppercase.contains("SG") || uppercase.contains("SINGAPORE") -> "Singapore"
            uppercase.contains("HK") || uppercase.contains("HONG KONG") || uppercase.contains("HONGKONG") -> "Hong Kong"
            uppercase.contains("DE") || uppercase.contains("GERMANY") || uppercase.contains("FRANKFURT") -> "Germany"
            uppercase.contains("UK") || uppercase.contains("LONDON") || uppercase.contains("UNITED KINGDOM") -> "United Kingdom"
            uppercase.contains("CA") || uppercase.contains("CANADA") || uppercase.contains("TORONTO") -> "Canada"
            uppercase.contains("NL") || uppercase.contains("NETHERLANDS") || uppercase.contains("AMSTERDAM") -> "Netherlands"
            uppercase.contains("FR") || uppercase.contains("FRANCE") || uppercase.contains("PARIS") -> "France"
            uppercase.contains("KR") || uppercase.contains("KOREA") || uppercase.contains("SEOUL") -> "South Korea"
            else -> "Unknown"
        }
    }
}
