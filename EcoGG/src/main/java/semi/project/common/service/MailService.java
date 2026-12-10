package semi.project.common.service;

import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.SpringTemplateEngine;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class MailService {
	private final JavaMailSender mailSender;
	private final SpringTemplateEngine templateEngine;
	
	/** Thymeleaf 템플릿을 이용하여 HTML 이메일을 발송하는 공통 메소드
	 * @param email 수신자 이메일 주소
	 * @param subject 이메일 제목
	 * @param templatePath 이메일 템플릿 경로
	 * @param context 템플릿에 전달할 데이터
	 * @throws IllegalStateException 이메일 발송 실패 시 발생
	 */
	public void sendMail(String email, String subject, String templatePath, Context context) {
		// Thymeleaf 템플릿을 처리하여 HTML 이메일 본문 생성
		String htmlContent = templateEngine.process(templatePath, context);
		
		//이메일 메시지 객체 생성
		MimeMessage mimeMessage = mailSender.createMimeMessage();
		
		// 이메일 정보 설정 및 발송
		MimeMessageHelper mimeMessageHelper = new MimeMessageHelper(mimeMessage, "UTF-8");
		try {
			mimeMessageHelper.setFrom("ecogg.noreply@gmail.com");
			mimeMessageHelper.setTo(email);
			mimeMessageHelper.setSubject(subject);
			mimeMessageHelper.setText(htmlContent, true);
			mailSender.send(mimeMessage);
		} catch (MessagingException | MailException e) {
			throw new IllegalStateException("이메일 발송에 실패했습니다.", e);
		}
	}
}
