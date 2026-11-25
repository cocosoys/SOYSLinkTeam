package soys.soyslinkteam.voice;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

/**
 * 语音票据：HMAC-SHA256 签发的短期令牌。
 *
 * <p>形如 {@code <base64url(body)>.<base64url(hmac)>}，载荷含 teamId / playerUuid / exp。
 * 密钥在插件启用时随机生成（重启即失效），由 {@link VoiceRelayServer} 与语音控制面
 * （{@code VoiceController}）共享同一实例，确保签发与校验使用同一密钥。</p>
 */
public class VoiceTicket {

    private static final long DEFAULT_TTL_MILLIS = 5L * 60L * 1000L; // 5 分钟

    private final byte[] secret;
    private final long ttlMillis;

    public VoiceTicket() {
        this(DEFAULT_TTL_MILLIS);
    }

    public VoiceTicket(long ttlMillis) {
        this.ttlMillis = ttlMillis;
        this.secret = new byte[32];
        new SecureRandom().nextBytes(this.secret);
    }

    /** 票据载荷。 */
    public static final class Payload {
        public final UUID teamId;
        public final UUID playerUuid;
        public final long exp;

        Payload(UUID teamId, UUID playerUuid, long exp) {
            this.teamId = teamId;
            this.playerUuid = playerUuid;
            this.exp = exp;
        }
    }

    /** 为某队伍成员签发一张票据。 */
    public String issue(UUID teamId, UUID playerUuid) {
        long exp = Instant.now().plusMillis(ttlMillis).toEpochMilli();
        String body = teamId.toString() + "|" + playerUuid.toString() + "|" + exp;
        return base64url(body.getBytes(StandardCharsets.UTF_8)) + "." + hmac(body);
    }

    /**
     * 校验票据。
     *
     * @return 校验通过且未过期时返回载荷；否则（格式错误 / 签名不符 / 过期）返回 null
     */
    public Payload verify(String token) {
        if (token == null) {
            return null;
        }
        int dot = token.indexOf('.');
        if (dot <= 0) {
            return null;
        }
        String bodyPart = token.substring(0, dot);
        String sigPart = token.substring(dot + 1);
        String body;
        try {
            body = new String(fromBase64url(bodyPart), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
        if (!constantTimeEquals(sigPart, hmac(body))) {
            return null;
        }
        String[] parts = body.split("\\|");
        if (parts.length != 3) {
            return null;
        }
        try {
            UUID teamId = UUID.fromString(parts[0]);
            UUID playerUuid = UUID.fromString(parts[1]);
            long exp = Long.parseLong(parts[2]);
            if (Instant.now().toEpochMilli() > exp) {
                return null;
            }
            return new Payload(teamId, playerUuid, exp);
        } catch (Exception e) {
            return null;
        }
    }

    private String hmac(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return base64url(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new IllegalStateException("HMAC 初始化失败", e);
        }
    }

    private static String base64url(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static byte[] fromBase64url(String s) {
        return Base64.getUrlDecoder().decode(s);
    }

    private static boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null) {
            return false;
        }
        byte[] ab = a.getBytes(StandardCharsets.UTF_8);
        byte[] bb = b.getBytes(StandardCharsets.UTF_8);
        if (ab.length != bb.length) {
            return false;
        }
        int result = 0;
        for (int i = 0; i < ab.length; i++) {
            result |= ab[i] ^ bb[i];
        }
        return result == 0;
    }
}
