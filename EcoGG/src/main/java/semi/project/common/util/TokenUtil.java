package semi.project.common.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

public class TokenUtil {
	public static String hashToken (String rawToken) {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			
			byte[] rawTokenBytes = rawToken.getBytes(StandardCharsets.UTF_8);
			
			byte[] hashBytes = digest.digest(rawTokenBytes);
			
			return HexFormat.of().formatHex(hashBytes);
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException("토큰 해시 변환 실패", e);
		}
	}
}
