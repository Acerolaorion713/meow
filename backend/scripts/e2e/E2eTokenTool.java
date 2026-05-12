import java.io.IOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

public class E2eTokenTool {
    private static final Base64.Encoder B64_URL = Base64.getUrlEncoder().withoutPadding();

    public static void main(String[] args) throws Exception {
        if (args.length < 1) {
            usage();
            System.exit(1);
        }
        String cmd = args[0];
        Map<String, String> opts = parseArgs(args);
        switch (cmd) {
            case "gen-keys" -> genKeys(opts);
            case "access-token" -> accessToken(opts);
            case "write-token" -> writeToken(opts);
            case "read-sign" -> readSign(opts);
            default -> {
                usage();
                System.exit(1);
            }
        }
    }

    private static void genKeys(Map<String, String> opts) throws Exception {
        String kid = require(opts, "kid");
        Path privateOut = Path.of(require(opts, "private-out"));
        Path jwksOut = Path.of(require(opts, "jwks-out"));

        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair kp = generator.generateKeyPair();

        byte[] privateBytes = kp.getPrivate().getEncoded();
        String privatePem = "-----BEGIN PRIVATE KEY-----\n" + wrap64(Base64.getEncoder().encodeToString(privateBytes)) + "\n-----END PRIVATE KEY-----\n";
        writeFile(privateOut, privatePem);

        RSAPublicKey pub = (RSAPublicKey) kp.getPublic();
        String n = B64_URL.encodeToString(unsigned(pub.getModulus()));
        String e = B64_URL.encodeToString(unsigned(pub.getPublicExponent()));

        String jwks = "{\n" +
            "  \"keys\": [\n" +
            "    {\n" +
            "      \"kty\": \"RSA\",\n" +
            "      \"kid\": \"" + jsonEscape(kid) + "\",\n" +
            "      \"use\": \"sig\",\n" +
            "      \"alg\": \"RS256\",\n" +
            "      \"n\": \"" + n + "\",\n" +
            "      \"e\": \"" + e + "\"\n" +
            "    }\n" +
            "  ]\n" +
            "}\n";
        writeFile(jwksOut, jwks);
        System.out.println("OK");
    }

    private static void accessToken(Map<String, String> opts) throws Exception {
        String secret = require(opts, "secret");
        String issuer = require(opts, "issuer");
        String userId = require(opts, "user-id");
        String username = require(opts, "username");
        String role = require(opts, "role");
        long ttl = Long.parseLong(require(opts, "ttl"));
        long iat = Instant.now().getEpochSecond();
        long exp = iat + ttl;

        String header = "{\"alg\":\"HS256\",\"typ\":\"JWT\"}";
        String payload = "{" +
            "\"iss\":\"" + jsonEscape(issuer) + "\"," +
            "\"sub\":\"" + jsonEscape(userId) + "\"," +
            "\"userId\":" + userId + "," +
            "\"username\":\"" + jsonEscape(username) + "\"," +
            "\"role\":\"" + jsonEscape(role) + "\"," +
            "\"type\":\"ACCESS\"," +
            "\"iat\":" + iat + "," +
            "\"exp\":" + exp +
            "}";

        String token = signHs256(header, payload, secret);
        System.out.println(token);
    }

    private static void writeToken(Map<String, String> opts) throws Exception {
        String pem = require(opts, "private-key");
        String issuer = require(opts, "issuer");
        String kid = require(opts, "kid");
        String bucket = require(opts, "bucket");
        String key = require(opts, "key");
        long ttl = Long.parseLong(require(opts, "ttl"));
        long iat = Instant.now().getEpochSecond();
        long exp = iat + ttl;

        String header = "{" +
            "\"alg\":\"RS256\"," +
            "\"typ\":\"JWT\"," +
            "\"kid\":\"" + jsonEscape(kid) + "\"" +
            "}";
        String payload = "{" +
            "\"iss\":\"" + jsonEscape(issuer) + "\"," +
            "\"sub\":\"oss-write-token\"," +
            "\"action\":\"oss:PutObject\"," +
            "\"bucket\":\"" + jsonEscape(bucket) + "\"," +
            "\"key\":\"" + jsonEscape(key) + "\"," +
            "\"iat\":" + iat + "," +
            "\"exp\":" + exp +
            "}";

        PrivateKey privateKey = loadPrivateKey(Path.of(pem));
        String token = signRs256(header, payload, privateKey);
        System.out.println(token);
    }

    private static void readSign(Map<String, String> opts) throws Exception {
        String secret = require(opts, "secret");
        String bucket = require(opts, "bucket");
        String key = require(opts, "key");
        String expires = require(opts, "expires");
        String payload = "r:" + bucket + ":" + key + ":" + expires;

        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] sig = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
        System.out.println(B64_URL.encodeToString(sig));
    }

    private static String signHs256(String header, String payload, String secret) throws Exception {
        String h = B64_URL.encodeToString(header.getBytes(StandardCharsets.UTF_8));
        String p = B64_URL.encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        String msg = h + "." + p;

        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] sig = mac.doFinal(msg.getBytes(StandardCharsets.UTF_8));
        return msg + "." + B64_URL.encodeToString(sig);
    }

    private static String signRs256(String header, String payload, PrivateKey privateKey) throws Exception {
        String h = B64_URL.encodeToString(header.getBytes(StandardCharsets.UTF_8));
        String p = B64_URL.encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        String msg = h + "." + p;

        Signature signature = Signature.getInstance("SHA256withRSA");
        signature.initSign(privateKey);
        signature.update(msg.getBytes(StandardCharsets.UTF_8));
        byte[] sig = signature.sign();
        return msg + "." + B64_URL.encodeToString(sig);
    }

    private static PrivateKey loadPrivateKey(Path pemPath) throws Exception {
        String pem = Files.readString(pemPath, StandardCharsets.UTF_8)
            .replace("-----BEGIN PRIVATE KEY-----", "")
            .replace("-----END PRIVATE KEY-----", "")
            .replaceAll("\\s", "");
        byte[] der = Base64.getDecoder().decode(pem);
        PKCS8EncodedKeySpec spec = new PKCS8EncodedKeySpec(der);
        return KeyFactory.getInstance("RSA").generatePrivate(spec);
    }

    private static Map<String, String> parseArgs(String[] args) {
        Map<String, String> map = new HashMap<>();
        for (int i = 1; i < args.length; i++) {
            if (!args[i].startsWith("--") || i + 1 >= args.length) {
                throw new IllegalArgumentException("Invalid args");
            }
            map.put(args[i].substring(2), args[++i]);
        }
        return map;
    }

    private static String require(Map<String, String> opts, String key) {
        String v = opts.get(key);
        if (v == null || v.isBlank()) {
            throw new IllegalArgumentException("Missing --" + key);
        }
        return v;
    }

    private static byte[] unsigned(BigInteger v) {
        byte[] b = v.toByteArray();
        if (b.length > 1 && b[0] == 0) {
            byte[] out = new byte[b.length - 1];
            System.arraycopy(b, 1, out, 0, out.length);
            return out;
        }
        return b;
    }

    private static String wrap64(String text) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < text.length(); i += 64) {
            int end = Math.min(i + 64, text.length());
            if (sb.length() > 0) sb.append('\n');
            sb.append(text, i, end);
        }
        return sb.toString();
    }

    private static String jsonEscape(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static void writeFile(Path path, String content) throws IOException {
        Path parent = path.getParent();
        if (parent != null) Files.createDirectories(parent);
        Files.writeString(path, content, StandardCharsets.UTF_8);
    }

    private static void usage() {
        System.out.println("E2eTokenTool commands: gen-keys, access-token, write-token, read-sign");
    }
}
