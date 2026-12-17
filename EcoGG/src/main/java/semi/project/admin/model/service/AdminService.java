package semi.project.admin.model.service;

import java.sql.Timestamp;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.core.exception.SdkClientException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import semi.project.admin.model.mapper.AdminMapper;
import semi.project.admin.model.vo.SanctionReason;
import semi.project.admin.model.vo.WithdrawMember;
import semi.project.common.service.S3Service;
import semi.project.community.model.vo.Board;
import semi.project.community.model.vo.CommunityReport;
import semi.project.community.model.vo.Reply;
import semi.project.member.model.vo.Member;
import semi.project.practice.model.vo.PageInfo;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;


@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class AdminService {
	
	private final AdminMapper mapper;
	private final S3Service s3Service;
	private final JsonMapper jsonMapper;
	
	// 회원 전체 조회
	public int getMemberCount() {
		return mapper.getMemberCount();
	}
	
	// 게시글 수 전체 조회
	public int getBoardCount() {
		return mapper.getBoardCount();
	}
	
	// 댓글 수 전체 조회
	public int getReplyCount() {
		return mapper.getReplyCount();
	}
	
	// 전체 신고 접수 수 조회
	public int getReportCount() {
		return (int) s3Service.listKeys("reports/")
				.stream()
				.filter(key -> key.endsWith(".json"))
				.count();
	}

	// 최신 공지사항 조회
	public List<Board> selectRecentNoticeList() {
		return mapper.selectRecentNoticeList();
	}
	
	// 오늘 가입 회원 수 조회
	public int getTodayJoinMemberCount() {
		return mapper.getTodayJoinMemberCount();
	}
	
	// 정지 회원 수 조회
	public int getStopMemberCount() {
		return mapper.getStopMemberCount();
	}
	
	// 전체 회원 목록 조회
	public List<Member> getMemberList() {
		return mapper.getMemberList();
	}
	
	// 신고 대상 회원 현재 상태 조회
	public Member getReportMemberStatus(int memberNo) {
		return mapper.getReportMemberStatus(memberNo);
	}
	
	// 회원 정지
	public int suspendMember(int memberNo, int reasonNo, int sanctionDays) {
		
		// 1. 정지 기간 검증
		if(sanctionDays != 0 && sanctionDays != 1
		   && sanctionDays !=3 && sanctionDays != 7 && sanctionDays != 30) {
			throw new IllegalArgumentException("잘못된 정지 기간입니다.");
		}
		
		// 2. 정지 사유 검증
		if(mapper.checkSanctionReason(reasonNo) != 1) {
			throw new IllegalArgumentException("잘못된 정지 사유입니다.");
		}
		
		// 3. 회원 상태 변경
		int result = mapper.suspendMember(memberNo);
		
		// 4. 제재 이력 저장
		if(result == 1) {
			int sanctionResult = mapper.insertSanction(
					memberNo, reasonNo, sanctionDays);
			if(sanctionResult != 1) {
				throw new IllegalStateException("제재 이력 저장 실패");
			}
		}
		
		return result;
	}
	
	// 회원 정지 해제
	public int releaseMember(int memberNo) {

	    // 1. 회원 상태 정상으로 변경
	    int result = mapper.releaseMember(memberNo);

	    // 2. 제재 이력 상태 변경
	    if(result == 1) {
	        int sanctionResult = mapper.releaseSanction(memberNo);

	        if(sanctionResult <= 0) {
	            throw new IllegalStateException("제재 이력 종료 실패");
	        }
	    }

	    return result;
	}
	
	// 정지 사유 전체 조회
	public List<SanctionReason> getSanctionReasonList() {
		return mapper.getSanctionReasonList();
	}

	public void releaseExpiredMembers() {
		
		// 1. 자동 정지 해제 기준 시간 조회
		Timestamp cutoff = mapper.getSanctionCutoff();
		
		// 2. 정지 기간이 만료된 회원 상태 변경
		int memberResult = mapper.releaseExpiredMembers(cutoff);
		
		// 3. 만료된 제재 이력 상태 변경
		int sanctionResult = mapper.expireSanctions(cutoff);
		
		// 4. 처리 결과 확인
//		if(memberResult > 0 || sanctionResult > 0) {
//			System.out.println("자동 정지 해제 회원 수 : " + memberResult);
//			System.out.println("만료된 제재 이력 수 : " + sanctionResult);
//		}
	}
	
	// 탈퇴 회원 목록 조회
	public List<WithdrawMember> getWithdrawMemberList() {
		return mapper.getWithdrawMemberList();
	}
	
	// 영구 삭제 가능 회원 수 조회
	public int getDeletableMemberCount() {
		return mapper.getDeletableMemberCount();
	}
	
	// 탈퇴 회원 영구 삭제
	@Transactional
	public int deleteWithdrawMember(int memberNo) {
		// 영구 삭제 대상 회원 확인 및 행 잠금
		Integer lockedMemberNo = mapper.lockDeletableMember(memberNo);
		if(lockedMemberNo == null) {
			return 0;
		}
		
		// 게시글, 댓글, 실천 활동, 대표 뱃지 회원 연결 해제
		mapper.detachMember("BOARD", memberNo);
		mapper.detachMember("REPLY", memberNo);
		mapper.detachMember("PRACTICE", memberNo);
		mapper.clearRepresentativeBadge(memberNo);
		
		// 좋아요, 비밀번호 재설정 토큰, 제재 기록 삭제
		mapper.deleteMemberRecords("BOARD_LIKE", memberNo);
		mapper.deleteMemberRecords("PASSWORD_RESET_TOKEN", memberNo);
		mapper.deleteMemberRecords("SANCTION", memberNo);
		// 획득 뱃지 및 등급 평가 이력 삭제
		mapper.deleteMemberRecords("MEMBER_BADGE", memberNo);
		mapper.deleteMemberRecords("MEMBER_GRADE_HISTORY", memberNo);
		
		// 탈퇴 회원 영구 삭제 및 결과 확인
		int result = mapper.deleteWithdrawMember(memberNo);
		if(result != 1) {
			throw new IllegalStateException("탈퇴 회원 영구 삭제에 실패했습니다.");
		}
		return result;
	}
	
	// 전체 게시글 수 조회
	public int getTotalBoardCount() {
		return mapper.getTotalBoardCount();
	}
	
	// 오늘 작성된 게시글 수 조회
	public int getTodayBoardCount() {
		return mapper.getTodayBoardCount();
	}
	
	// 삭제 게시글 수 조회
	public int getDeletedBoardCount() {
		return mapper.getDeletedBoardCount();
	}
	
	// 관리자 게시글 목록 조회 및 검색 (페이징)
	public ArrayList<Board> getAdminBoardList(
	        Integer categoryNo, String searchType,
	        String keyword, String boardStatus,
	        String sortBy, String sortOrder, PageInfo pi,
	        Map<Integer, Integer> reportCountMap) {

	    int offset = (pi.getCurrentPage() - 1) * pi.getBoardLimit();
	    int limit = pi.getBoardLimit();

	    // 신고 횟수 정렬 여부 확인
	    boolean reportSort = "reports".equals(sortBy)
	                         && reportCountMap != null;

	    // 신고 정렬 시 전체 목록 조회
	    ArrayList<Board> boardList = mapper.getAdminBoardList(
	            categoryNo, searchType, keyword, boardStatus,
	            reportSort ? "date" : sortBy,
	            reportSort ? "desc" : sortOrder,
	            reportSort ? 0 : offset,
	            reportSort ? 0 : limit);

	    // 게시글별 신고 횟수 설정
	    for(Board board : boardList) {
	        board.setReportCount(reportCountMap == null
	                ? null
	                : reportCountMap.getOrDefault(board.getBoardNo(), 0));
	    }

	    // 신고 횟수 정렬
	    if(reportSort) {

	        Comparator<Board> comparator =
	                Comparator.comparingInt(Board::getReportCount);

	        if("desc".equals(sortOrder)) {
	            comparator = comparator.reversed();
	        }

	        boardList.sort(comparator);

	        // 정렬 후 페이징
	        int fromIndex = Math.min(offset, boardList.size());
	        int toIndex = Math.min(fromIndex + limit, boardList.size());

	        return new ArrayList<>(
	                boardList.subList(fromIndex, toIndex));
	    }

	    return boardList;
	}
	
	// 검색 조건에 해당하는 전체 게시글 수 조회
	public int getAdminBoardListCount(Integer categoryNo, String searchType, String keyword, String boardStatus) {
		return mapper.getAdminBoardListCount(categoryNo, searchType, keyword, boardStatus);
	}
	
	// 관리자 게시글 상세 조회
	public Board getAdminBoardDetail(int boardNo) {
		return mapper.getAdminBoardDetail(boardNo);
	}
	
	// 관리자 게시글 수정
	public int updateAdminBoard(Board board) {
		return mapper.updateAdminBoard(board);
	}
	
	// 관리자 게시글 삭제 및 복구
	public int updateAdminBoardStatus(int boardNo, String boardStatus) {
		return mapper.updateAdminBoardStatus(boardNo, boardStatus);
	}
	
	// 관리자 게시글 일괄 삭제 및 복구
	public int updateAdminBoardStatusList(ArrayList<Integer> boardNos, String boardStatus) {
		return mapper.updateAdminBoardStatusList(boardNos, boardStatus);
	}
	
	// 전체 댓글 수 조회
	public int getTotalReplyCount() {
		return mapper.getTotalReplyCount();
	}
	
	// 오늘 작성된 댓글 수 조회
	public int getTodayReplyCount() {
		return mapper.getTodayReplyCount();
	}
	
	// 삭제된 댓글 수 조회
	public int getDeletedReplyCount() {
		return mapper.getDeletedReplyCount();
	}
	
	// 검색 조건에 따른 댓글 목록 조회 (페이징)
	public ArrayList<Reply> getAdminReplyList(
	        Integer categoryNo, String searchType,
	        String keyword, String replyStatus,
	        String sortBy, String sortOrder, PageInfo pi,
	        Map<Integer, Integer> reportCountMap) {

	    int offset = (pi.getCurrentPage() - 1) * pi.getBoardLimit();
	    int limit = pi.getBoardLimit();

	    // 신고 횟수 정렬 여부 확인
	    boolean reportSort = "reports".equals(sortBy)
	                         && reportCountMap != null;

	    // 신고 정렬 시 전체 목록 조회
	    ArrayList<Reply> replyList = mapper.getAdminReplyList(
	            categoryNo, searchType, keyword, replyStatus,
	            reportSort ? "desc" : sortOrder,
	            reportSort ? 0 : offset,
	            reportSort ? 0 : limit);

	    // 댓글별 신고 횟수 설정
	    for(Reply reply : replyList) {
	        reply.setReportCount(reportCountMap == null
	                ? null
	                : reportCountMap.getOrDefault(reply.getReplyNo(), 0));
	    }

	    // 신고 횟수 정렬
	    if(reportSort) {

	        Comparator<Reply> comparator =
	                Comparator.comparingInt(Reply::getReportCount);

	        if("desc".equals(sortOrder)) {
	            comparator = comparator.reversed();
	        }

	        replyList.sort(comparator);

	        // 정렬 후 페이징
	        int fromIndex = Math.min(offset, replyList.size());
	        int toIndex = Math.min(fromIndex + limit, replyList.size());

	        return new ArrayList<>(
	                replyList.subList(fromIndex, toIndex));
	    }

	    return replyList;
	}
	
	// 검색 조건에 해당하는 전체 댓글 수 조회
	public int getAdminReplyListCount(Integer categoryNo, String searchType, String keyword, String replyStatus) {
	    return mapper.getAdminReplyListCount(categoryNo, searchType, keyword, replyStatus);
	}

	// 관리자 댓글 상세보기
	public Reply getAdminReplyDetail(int replyNo) {
	    return mapper.getAdminReplyDetail(replyNo);
	}

	// 관리자 댓글 개별 삭제 및 복구
	public int updateAdminReplyStatus(int replyNo, String replyStatus) {
		return mapper.updateAdminReplyStatus(replyNo, replyStatus);
	}
	
	// 관리자 댓글 일괄 삭제 및 복구
	public int updateAdminReplyStatusList(ArrayList<Integer> replyNos, String replyStatus) {
		return mapper.updateAdminReplyStatusList(replyNos, replyStatus);
	}
	
	// 신고 JSON 데이터 안전하게 변환
	private CommunityReport parseReport(byte[] jsonData, String key) {
		
		// 파일이 없거나 비어 있는 경우
		if(jsonData == null || jsonData.length == 0) {
			log.warn("신고 파일이 없거나 비어 있습니다. key={}", key);
			return null;
		}
		
		try {
			CommunityReport report = jsonMapper.readValue(jsonData, CommunityReport.class);
			
			if(report == null) {
				log.warn("신고 데이터가 null입니다. key={}", key);
				return null;
			}
			
			// 신고 유형 검증
			if(!"BOARD".equals(report.getReportType()) && !"REPLY".equals(report.getReportType())) {
				log.warn("잘못된 신고 유형입니다. key={}", key);
				return null;
			}
			
			// 신고 상태 검증
			if(!"PENDING".equals(report.getReportStatus())
					&& !"RESOLVED".equals(report.getReportStatus())
					&& !"REJECTED".equals(report.getReportStatus())) {
				log.warn("잘못된 신고 상태입니다. key={}", key);
				return null;
			}
			
			// 신고자 및 게시글 번호 검증
			if(report.getReporterNo() <= 0 || report.getBoardNo() <= 0) {
				log.warn("잘못된 신고 번호입니다. key={}", key);
				return null;
			}
			
			// 댓글 신고 번호 검증
			if("REPLY".equals(report.getReportType())
			        && (report.getReplyNo() == null || report.getReplyNo() <= 0)) {
			    log.warn("잘못된 댓글 번호입니다. key={}", key);
			    return null;
			}

			// 신고 날짜 누락 검증
			if(report.getReportDate() == null || report.getReportDate().isBlank()) {
			    log.warn("신고 날짜가 누락되었습니다. key={}", key);
			    return null;
			}

			// 신고 날짜 형식 검증
			try {
			    OffsetDateTime.parse(report.getReportDate());
			} catch(DateTimeParseException e) {
			    log.warn("잘못된 신고 날짜입니다. key={}", key);
			    return null;
			}
			
			// 신고 데이터 기준 정상 S3 저장 경로 생성
			String expectedKey;
			
			if("BOARD".equals(report.getReportType())) {
				
				expectedKey = "reports/board/" + report.getBoardNo() + "/" + report.getReporterNo() + ".json";
				
			} else {
				
				expectedKey = "reports/reply/" + report.getReplyNo() + "/" + report.getReporterNo() + ".json";
			}
			
			// 실제 S3 저장 경로와 신고 데이터 비교
			if(!expectedKey.equals(key)) {
				log.warn("신고 저장 경로 불일치. key={}, expectedKey={}", key, expectedKey);
				return null;
			}
			
			return report;
			
		} catch(JacksonException e) {
			log.warn("신고 JSON 변환 실패. key={}", key);
			return null;
		}
	}
	
	// 신고 상태별 건수 조회
	private int getReportCountByStatus(String status) {

	    return (int) getAdminReportList()
	            .stream()
	            .filter(report ->
	                    status.equals(report.getReportStatus()))
	            .count();
	}
	
	// 미처리 신고 건수 조회
	public int getPendingReportCount() {
		return getReportCountByStatus("PENDING");
	}
	
	// 처리 완료 신고 건수 조회
	public int getResolvedReportCount() {
		return getReportCountByStatus("RESOLVED");
	}
	
	// 반려 신고 건수 조회
	public int getRejectedReportCount() {
		return getReportCountByStatus("REJECTED");
	}
	
	// 관리자 전체 신고 목록 병렬 조회
	public List<CommunityReport> getAdminReportList() {

	    // JSON 파일 목록 조회
	    List<String> keys = s3Service.listKeys("reports/")
	            .stream()
	            .filter(key -> key.endsWith(".json"))
	            .toList();

	    List<CommunityReport> reportList = new ArrayList<>();

	    // 최대 5개 파일 동시 조회
	    try (ExecutorService executor = Executors.newFixedThreadPool(5)) {

	        List<Future<CommunityReport>> futures = new ArrayList<>();

	        // 신고 파일 병렬 다운로드
	        for(String key : keys) {
	            futures.add(executor.submit(() -> {

	                byte[] jsonData = s3Service.downloadBytes(key);

	                return parseReport(jsonData, key);
	            }));
	        }

	        // 조회 결과 수집
	        for(Future<CommunityReport> future : futures) {

	            CommunityReport report = future.get();

	            if(report != null) {
	                reportList.add(report);
	            }
	        }

	    } catch(InterruptedException e) {

	        Thread.currentThread().interrupt();

	        throw SdkClientException.builder()
	                .message("신고 목록 조회 중단")
	                .cause(e)
	                .build();

	    } catch(ExecutionException e) {

	        if(e.getCause() instanceof SdkException sdkException) {
	            throw sdkException;
	        }

	        throw SdkClientException.builder()
	                .message("신고 목록 병렬 조회 실패")
	                .cause(e.getCause())
	                .build();
	    }

	    return reportList;
	}
	
	// 게시글 및 댓글별 신고 횟수 집계
	public Map<Integer, Integer> getReportCountMap(
			List<CommunityReport> reportList, String reportType) {
		
		Map<Integer, Integer> reportCountMap = new HashMap<>();
		
		for(CommunityReport report : reportList) {
			
			// 신고 유형 확인
			if(!reportType.equals(report.getReportType())) {
				continue;
			}
			
			// 신고 대상 번호 가져오기
			Integer targetNo;
			
			if("BOARD".equals(reportType)) {
				targetNo = report.getBoardNo();
				
			} else if("REPLY".equals(reportType)) {
				targetNo = report.getReplyNo();
				
			} else {
				continue;
				
			}
			
			// 잘못된 신고 대상 번호 제외
			if(targetNo == null || targetNo <= 0) {
				continue;
				
			}
			
			// 신고 횟수 누적
			reportCountMap.merge(targetNo, 1, Integer::sum);
		}
		
		return reportCountMap;
	}
	
	// 신고 관련 회원 닉네임 조회
	public Map<Integer, String> getReportMemberMap(List<CommunityReport> reportList) {
		
		Set<Integer> memberNos = new HashSet<>();
		Map<Integer, String> memberMap = new HashMap<>();
		
		// 신고 관련 회원 번호 수집
		for(CommunityReport report : reportList) {
			
			memberNos.add(report.getReporterNo());
			
			if(report.getTargetMemberNo() != null) {
				memberNos.add(report.getTargetMemberNo());
			}
			
			// 처리 관리자 번호 수집
			if(report.getProcessedBy() != null) {
				memberNos.add(report.getProcessedBy());
			}
		}
		
		// 조회할 회원이 없는 경우
		if(memberNos.isEmpty()) {
			return memberMap;
		}
		
		// 회원 정보 조회
		List<Member> memberList = mapper.getReportMemberList(new ArrayList<>(memberNos));
		
		// 회원 번호와 닉네임 저장
		for(Member member : memberList) {
			memberMap.put(member.getMemberNo(), member.getMemberNickName());
			
		}
		
		return memberMap;
	}
	
	// 관리자 신고 목록 검색 및 필터
	public List<CommunityReport> filterReportList(List<CommunityReport> reportList,
												  String reportType,
												  String reportStatus,
												  String keyword) {
		List<CommunityReport> filteredList = new ArrayList<>();
		
		for(CommunityReport report : reportList) {
			
			// 신고 유형 필터
			if(!"all".equals(reportType) && !reportType.equals(report.getReportType())) {
				continue;
			}
			
			// 신고 상태 필터
			if(!"all".equals(reportStatus) && !reportStatus.equals(report.getReportStatus())) {
				continue;
			}
			
			// 검색어 필터
			if(!keyword.isBlank()) {
				
				boolean titleMatch = report.getTargetTitle() != null
						&& report.getTargetTitle().contains(keyword);
				
				boolean contentMatch = report.getTargetContent() != null
						&& report.getTargetContent().contains(keyword);
				
				boolean detailMatch = report.getReportDetail() != null
						&& report.getReportDetail().contains(keyword);
				
				if(!titleMatch && !contentMatch && !detailMatch) {
					continue;
				}
 			}
			
			// 검색 조건에 맞는 신고 추가
			filteredList.add(report);
		}
		
		return filteredList;
	}
	
	// 관리자 신고 처리 완료 및 반려
	public int updateAdminReportStatus(String reportType, int targetNo, int reporterNo, String reportStatus,
									   int processedBy, String processReason) {
		// 신고 유형에 따른 S3 저장 경로 생성
		String key;
		
		if("BOARD".equals(reportType)) {
			
			key = "reports/board/" + targetNo + "/" + reporterNo + ".json";
			
		} else if("REPLY".equals(reportType)) {
			
			key = "reports/reply/" + targetNo + "/" + reporterNo + ".json";
			
		} else {
			return -2;
		}
		
		// 변경할 신고 상태 검증
		if(!"RESOLVED".equals(reportStatus) && !"REJECTED".equals(reportStatus)) {
			return -2;
			
		}
		
		// S3 신고 데이터 및 ETag 조회
		var storedReport = s3Service.downloadBytesWithETag(key);
		
		// 신고 데이터 존재 여부 확인
		if(storedReport == null) {
			return 0;
			
		}
		
		// 신고 JSON 데이터 안전하게 변환
		CommunityReport report = parseReport(storedReport.data(), key);
		
		// 비정상 신고 데이터 처리 방지
		if(report == null) {
			return -2;
		}
		
		// 이미 처리된 신고인지 확인
		if(!"PENDING".equals(report.getReportStatus())) {
		    return -1;
		    
		}
		
		// 신고  처리 정보 변경
		report.setReportStatus(reportStatus);
		report.setProcessedBy(processedBy);
		report.setProcessReason(processReason);
		report.setProcessedDate(OffsetDateTime.now(
									ZoneId.of("Asia/Seoul")).toString());
		
		// 변경된 신고 객체를 JSON으로 변환
		byte[] jsonData = jsonMapper.writeValueAsBytes(report);
		
		// 기존 파일이 변경되지 않을 경우에만 저장
		boolean updated = s3Service.uploadBytesIfMatch(key, jsonData, "application/json", storedReport.eTag());
		
		// 처리 결과 반환
		
		return updated ? 1 : -1;
		
	}
	
	// 환경 보호 활동 카테고리별 실천 건수 조회
	public List<Integer> getActivityCounts() {
		return mapper.getActivityCounts();
	}
	
}
