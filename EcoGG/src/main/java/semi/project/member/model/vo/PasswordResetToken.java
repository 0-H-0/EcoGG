package semi.project.member.model.vo;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PasswordResetToken {
	private int tokenNo; 				// 토큰 고유번호(PK)
	private int memberNo;				// 회원 번호(FK)
	private String tokenHash;			// SHA-256으로 변환된 토큰 해시값
	private LocalDateTime createdDate;	// 토큰 발급 일시
	private LocalDateTime expireDate;	// 토큰 만료 일시
	private LocalDateTime usedDate;	// 토큰 사용 일시(NULL: 미사용)
	private LocalDateTime revokedDate;	// 토큰 무효화 일시(NULL: 무효화되지 않음)
}
