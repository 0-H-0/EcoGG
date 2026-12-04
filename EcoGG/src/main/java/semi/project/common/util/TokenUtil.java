package semi.project.common.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

public class TokenUtil {
	/** 원본 토큰을 DB에 직접 저장하지 않도록 SHA-256 해시 처리
	 * @param rawToken 이메일 링크에 사용되는 원본 비밀번호 재설정 토큰
	 * @return SHA-256으로 변환된 64자리 16진수 해시 문자열
	 * @throws IllegalStateException SHA-256 알고리즘을 사용할 수 없는 경우
	 */
	public static String hashToken (String rawToken) {
		try {
			// SHA-256 해시 알고리즘을 사용하기 위한 MessageDigest 객체 생성
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			
			// 원본 토큰을 UTF-8 형식의 바이트 배열로 변환
			byte[] rawTokenBytes = rawToken.getBytes(StandardCharsets.UTF_8);
			
			// SHA-256 알고리즘을 적용하여 32바이트의 해시값 생성
			byte[] hashBytes = digest.digest(rawTokenBytes);
			
			// DB 저장 및 비교를 위해 해시값을 64자리 16진수 문자열로 변환
			return HexFormat.of().formatHex(hashBytes);
		} catch (NoSuchAlgorithmException e) {
			// 해시 알고리즘을 사용할 수 없는 경우 토큰 처리 중단
			throw new IllegalStateException("토큰 해시 변환 실패", e);
		}
	}
}
