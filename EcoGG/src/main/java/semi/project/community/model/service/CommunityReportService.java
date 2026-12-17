package semi.project.community.model.service;

import java.time.OffsetDateTime;
import java.time.ZoneId;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import semi.project.common.service.S3Service;
import semi.project.community.model.vo.CommunityReport;
import tools.jackson.databind.json.JsonMapper;

@Service
@RequiredArgsConstructor
public class CommunityReportService {

	private final S3Service s3Service;
	private final JsonMapper jsonMapper;

	private static final String REPORT_PREFIX = "reports/";

	// 게시글 및 댓글 신고 저장
	public boolean saveReport(CommunityReport report) {
		
		// 신고 접수 정보 설정
		report.setReportDate(OffsetDateTime.now(ZoneId.of("Asia/Seoul")).toString());
		
		report.setReportStatus("PENDING");
		report.setProcessedDate(null);
		report.setProcessedBy(null);
		report.setProcessReason(null);
		
		// 신고 파일 저장 경로 생성
		String key = buildReportKey(report);
		
		// JSON데이터 변환
		byte[] jsonData = jsonMapper.writeValueAsBytes(report);
		
		// 중복 신고 방지 + S3 저장
		return s3Service.uploadBytesIfAbsent(key, jsonData, "application/json");
	}
		// 신고 유형별 S3 Key 생성
	private String buildReportKey(CommunityReport report) {
		
		// 신고자 및 게시글 번호 검증
		if(report.getReporterNo() <= 0 || report.getBoardNo() <= 0) {
			throw new IllegalArgumentException("올바르지 않은 신고 번호입니다.");
		}
		
		if ("BOARD".equals(report.getReportType())) {

			return REPORT_PREFIX + "board/" + report.getBoardNo() + "/" + report.getReporterNo() + ".json";

		} else if ("REPLY".equals(report.getReportType())) {

			if (report.getReplyNo() == null || report.getReplyNo() <= 0) {

				throw new IllegalArgumentException("올바르지 않은 댓글 번호입니다.");
			}

			return REPORT_PREFIX + "reply/" + report.getReplyNo() + "/" + report.getReporterNo() + ".json";
		}

		throw new IllegalArgumentException("올바르지 않은 신고 유형입니다.");
	}

}
