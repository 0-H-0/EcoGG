// 댓글 수정창 열기 및 닫기
function toggleReplyEdit(button) {
    const replyNo = button.dataset.replyNo;

    const editForm = document.getElementById(
        'reply-edit-' + replyNo
    );

    if (editForm != null) {
        editForm.classList.toggle('d-none');
    }
}

// 좋아요 관련 요소 가져오기
const likeForm = document.getElementById('boardLikeForm');

const likeButton = likeForm.querySelector('.like-button');

const heart = likeButton.querySelector('svg');

const likeCount = document.getElementById('likeCount');

const likeMemberList = document.getElementById('likeMemberList');

// 좋아요 등록 및 취소 (AJAX)
likeForm.addEventListener('submit', async function(event) {
    // 기존 form 제출 방지
    event.preventDefault();

    // 중복 클릭 방지
    if (likeButton.disabled) {
        return;
    }

    likeButton.disabled = true;

    try {
        const data = await requestCommunityPost(
            likeForm,
            '좋아요 처리에 실패했습니다.'
        );

        if (data == null) {
            return;
        }
        // 하트 색상 변경
        heart.setAttribute(
            'fill',
            data.liked ? '#dc3545' : 'none'
        );

        heart.setAttribute(
            'stroke',
            data.liked ? '#dc3545' : '#858585'
        );

        likeButton.setAttribute(
            'aria-pressed',
            String(data.liked)
        );

        likeCount.textContent = data.likeCount;

        updateLikeMemberList(data.likeMemberList);

        // 기존 애니메이션 클래스 제거
        likeButton.classList.remove('like-animation');

        // 애니메이션 재실행을 위한 화면 갱신
        void likeButton.offsetWidth;

        // 좋아요 등록 시 애니메이션 실행
        if (data.liked) {
            likeButton.classList.add('like-animation');
        }
    } catch (error) {
        console.error(error);

        alert('서버와 통신 중 오류가 발생했습니다.');
    } finally {
        // 좋아요 버튼 다시 활성화
        likeButton.disabled = false;
    }
});

// 좋아요 회원 목록 갱신
function updateLikeMemberList(members) {
    likeMemberList.replaceChildren();

    if (members.length === 0) {
        const empty = document.createElement('div');

        empty.className = 'text-center text-muted py-3';

        empty.textContent =
            '아직 좋아요를 누른 회원이 없습니다.';

        likeMemberList.appendChild(empty);
        return;
    }

    members.forEach(function(nickname) {
        const member = document.createElement('div');

        member.className = 'border-bottom py-3';

        member.textContent = nickname;

        likeMemberList.appendChild(member);
    });
}

// 댓글 관련 요소 가져오기
const replyInsertForm = document.getElementById('replyInsertForm');
const replyList = document.getElementById('replyList');
const replyCount = document.getElementById('replyCount');
const replyTemplate = document.getElementById('replyTemplate');
const replyPagination = document.getElementById('replyPagination');

// 댓글 등록 (AJAX)
if (replyInsertForm != null) {
    replyInsertForm.addEventListener('submit', async function(event) {
        // 기본 form 제출 방지
        event.preventDefault();

        const submitButton =
            replyInsertForm.querySelector('button[type="submit"]');

        const replyInput =
            replyInsertForm.querySelector('textarea[name="replyContent"]');

        if (replyInput.value.trim() === '') {
            alert('댓글 내용을 입력해주세요.');
            replyInput.focus();
            return;
        }

        if (!updateCharCount(replyInput)) {
            alert('댓글은 1,000자 이하로 입력해주세요.');
            replyInput.focus();
            return;
        }

        // 중복 등록 방지
        if (submitButton.disabled) {
            return;
        }

        submitButton.disabled = true;
        replyInput.readOnly = true;

        try {
            const data = await requestCommunityPost(
                replyInsertForm,
                '댓글 등록에 실패했습니다.'
            );

            if (data == null) {
                return;
            }

            // 댓글 목록 갱신
            renderReplyList(
                data.replyList,
                data.loginMemberNo
            );

            // 댓글 개수 갱신
            replyCount.textContent = data.replyCount;
			
			// 댓글 페이지 번호 갱신
			updateReplyPagination(data);
			
            replyInput.value = '';
            updateCharCount(replyInput);
        } catch (error) {
            console.error(error);

            alert('서버와 통신 중 오류가 발생했습니다.');
        } finally {
            submitButton.disabled = false;
            replyInput.readOnly = false;
        }
    });
}

// 댓글 목록 갱신
function renderReplyList(replies, loginMemberNo) {
    // 기존 댓글 목록 초기화
    replyList.replaceChildren();

    if (replies.length === 0) {
        const empty = document.createElement('div');

        empty.className = 'text-muted text-center py-3';

        empty.textContent = '등록된 댓글이 없습니다.';

        replyList.appendChild(empty);
        return;
    }

    // 댓글 목록 반복 출력
    replies.forEach(function(reply) {
        // HTML 템플릿 복제
        const clone = replyTemplate.content.cloneNode(true);

        clone.querySelector('.reply-nickname').textContent =
            reply.memberNickname;

        clone.querySelector('.reply-date').textContent =
            formatReplyDate(reply.createDate);

        clone.querySelector('.reply-content').textContent =
            reply.replyContent;

        // 댓글 신고 버튼 설정
        const reportButton =
            clone.querySelector('.reply-report-button');

        if (reportButton != null
            && loginMemberNo != null
            && Number(reply.memberNo) !== Number(loginMemberNo)) {

            reportButton.classList.remove('d-none');

            reportButton.dataset.replyNo = reply.replyNo;
        }
        // 댓글 작성자 권한 확인
        const ownerActions =
            clone.querySelector('.reply-owner-actions');

        if (Number(reply.memberNo) === Number(loginMemberNo)
            && loginMemberNo != null) {
            ownerActions.classList.remove('d-none');

            // 댓글 번호 설정
            clone.querySelectorAll('input[name="replyNo"]')
                .forEach(function(input) {
                    input.value = reply.replyNo;
                });

            // 수정 버튼 댓글 번호 설정
            clone.querySelector('.reply-edit-button')
                .dataset.replyNo = reply.replyNo;

            // 수정 취소 버튼 댓글 번호 설정
            clone.querySelector('.reply-cancel-button')
                .dataset.replyNo = reply.replyNo;

            // 댓글 수정 폼 ID 설정
            clone.querySelector('.reply-edit-form').id =
                'reply-edit-' + reply.replyNo;

            // 댓글 수정창에 기존 내용 설정
            const editInput = clone.querySelector('textarea[name="replyContent"]');

            editInput.value = reply.replyContent;

            // 기존 댓글 글자 수 표시
            updateCharCount(editInput);


        } else if (replyList.dataset.adminDelete === 'true') {

            // 관리자 댓글 관리 영역 표시
            ownerActions.classList.remove('d-none');

            // 삭제할 댓글 번호 설정
            ownerActions.querySelector(
                '.reply-delete-form input[name="replyNo"]'
            ).value = reply.replyNo;

            // 관리자는 타인의 댓글 수정 불가
            ownerActions.querySelector('.reply-edit-button').remove();

            ownerActions.querySelector('.reply-edit-form').remove();

        } else {

            // 일반 회원은 타인의 댓글 관리 영역 제거
            ownerActions.remove();
        }

        // 댓글 목록에 추가
        replyList.appendChild(clone);
    });
}

// 댓글 페이지 번호 갱신
function updateReplyPagination(data) {

    if (replyPagination == null) {
        return;
    }
	
	// 댓글 입력·수정·삭제 폼의 페이지 번호 갱신
	document.querySelectorAll('input[name="replyPage"]')
	    .forEach(function(input) {
	        input.value = data.replyPage;
	    });
	
    // 기존 페이지 번호 초기화
    replyPagination.replaceChildren();

    // 페이지가 하나 이하라면 페이지 영역 숨기기
    if (data.replyMaxPage <= 1) {
        replyPagination.classList.add('d-none');
        return;
    }

    // 페이지가 여러 개라면 페이지 영역 표시
    replyPagination.classList.remove('d-none');

    // 페이지 번호 링크 생성 함수
    function createPageLink(page, text, active) {

        const link = document.createElement('a');

        // 현재 주소의 검색 조건 등을 유지
        const url = new URL(window.location.href);

        url.searchParams.set('replyPage', page);

        link.href = url.toString();
        link.textContent = text;

        // 현재 페이지 표시
        if (active) {
            link.classList.add('active');
        }

        return link;
    }

    // 이전 페이지 버튼
    if (data.replyPage > 1) {
        replyPagination.appendChild(
            createPageLink(data.replyPage - 1, '이전', false)
        );
    }

    // 페이지 번호 생성
    for (
        let page = data.replyStartPage;
        page <= data.replyEndPage;
        page++
    ) {
        replyPagination.appendChild(
            createPageLink(
                page,
                page,
                page === data.replyPage
            )
        );
    }

    // 다음 페이지 버튼
    if (data.replyPage < data.replyMaxPage) {
        replyPagination.appendChild(
            createPageLink(data.replyPage + 1, '다음', false)
        );
    }
}


// 댓글 작성일 형식 변환
function formatReplyDate(value) {
    if (value == null) {
        return '';
    }

    if (typeof value === 'string'
        && /^\d{4}-\d{2}-\d{2}/.test(value)) {
        return value.substring(0, 10);
    }

    const date = new Date(value);

    if (Number.isNaN(date.getTime())) {
        return '';
    }

    const year = date.getFullYear();

    const month = String(date.getMonth() + 1)
        .padStart(2, '0');

    const day = String(date.getDate())
        .padStart(2, '0');
    return year + '-' + month + '-' + day;
}

// 댓글 수정 (AJAX)
replyList.addEventListener('submit', async function(event) {
    const form = event.target;

    // 댓글 수정 폼인지 확인
    if (!form.classList.contains('reply-edit-form')) {
        return;
    }

    // 기본 form 제출 방지
    event.preventDefault();

    const submitButton =
        form.querySelector('button[type="submit"]');

    const replyInput =
        form.querySelector('textarea[name="replyContent"]');

    if (replyInput.value.trim() === '') {
        alert('댓글 내용을 입력해주세요.');
        replyInput.focus();
        return;
    }

    if (!updateCharCount(replyInput)) {
        alert('댓글은 1,000자 이하로 입력해주세요.');
        replyInput.focus();
        return;
    }

    // 중복 요청 방지
    if (submitButton.disabled) {
        return;
    }

    submitButton.disabled = true;
    replyInput.readOnly = true;

    try {
        const data = await requestCommunityPost(
            form,
            '댓글 수정에 실패했습니다.'
        );

        if (data == null) {
            return;
        }

        // 댓글 목록 갱신
        renderReplyList(
            data.replyList,
            data.loginMemberNo
        );

        // 댓글 개수 갱신
        replyCount.textContent = data.replyCount;

        // 댓글 페이지 번호 갱신
        updateReplyPagination(data);

    } catch (error) {
        console.error(error);
        alert('서버와 통신 중 오류가 발생했습니다.');
    } finally {
        submitButton.disabled = false;
        replyInput.readOnly = false;
    }
});

// 댓글 삭제 (AJAX)
replyList.addEventListener('submit', async function(event) {
    const form = event.target;

    if (!form.classList.contains('reply-delete-form')) {
        return;
    }

    // 기본 form 제출 방지
    event.preventDefault();

    const submitButton =
        form.querySelector('button[type="submit"]');

    // 중복 삭제 요청 방지
    if (submitButton.disabled) {
        return;
    }

    // 댓글 삭제 확인
    if (!confirm('댓글을 삭제하시겠습니까?')) {
        return;
    }

    submitButton.disabled = true;

    try {
        const data = await requestCommunityPost(
            form,
            '댓글 삭제에 실패했습니다.'
        );

        if (data == null) {
            return;
        }

        // 댓글 목록 갱신
        renderReplyList(
            data.replyList,
            data.loginMemberNo
        );

        // 댓글 개수 갱신
        replyCount.textContent = data.replyCount;
		
		// 댓글 페이지 번호 갱신
		updateReplyPagination(data);
		
    } catch (error) {
        console.error(error);

        alert('서버와 통신 중 오류가 발생했습니다.');
    } finally {
        submitButton.disabled = false;
    }
});

// 최초 댓글 입력창 글자 수 표시
document.querySelectorAll('textarea[name="replyContent"][data-max-length]')
    .forEach(function(input) {

        updateCharCount(input);

    });

// 댓글 입력 시 실시간 글자 수 갱신
document.addEventListener('input', function(event) {

    const input = event.target;

    if (input.matches('textarea[name="replyContent"][data-max-length]')) {

        updateCharCount(input);

    }

});


// 나눔 상태 관련 요소
const shareStatusForm =
    document.getElementById('shareStatusForm');

const shareStatusBadge =
    document.getElementById('shareStatusBadge');

// 나눔 상태별 표시 정보
const shareStatusInfo = {

    AVAILABLE: {
        text: '나눔 가능',
        className: 'share-available'
    },

    RESERVED: {
        text: '나눔 진행 중',
        className: 'share-reserved'
    },

    COMPLETED: {
        text: '나눔 완료',
        className: 'share-completed'
    }
};

// 나눔 상태 변경 (AJAX)
if (shareStatusForm && shareStatusBadge) {

    const shareButtons =
        shareStatusForm.querySelectorAll('.share-option');

    shareStatusForm.addEventListener('submit', async function(event) {

        event.preventDefault();

        // 클릭한 버튼 가져오기
        const selectedButton = event.submitter;

        if (!selectedButton || selectedButton.disabled) {
            return;
        }

        // 이미 선택된 상태라면 요청하지 않음
        if (selectedButton.getAttribute('aria-pressed') === 'true') {
            return;
        }

        // 변경할 상태값
        const shareStatus = selectedButton.value;

        // 서버에 전달할 데이터
        const formData = new FormData(shareStatusForm);

        formData.set('shareStatus', shareStatus);

        // 중복 요청 방지
        shareButtons.forEach(function(button) {
            button.disabled = true;
        });

        try {
            const data = await requestCommunityPost(
                shareStatusForm,
                '나눔 상태 변경에 실패했습니다.',
                formData
            );

            if (data == null) {
                return;
            }
            // 변경된 나눔 상태 표시 정보
            const statusInfo = shareStatusInfo[data.shareStatus];

            if (!statusInfo) {
                alert('나눔 상태를 확인할 수 없습니다.');
                return;
            }

            // 기존 상태 클래스 제거
            shareStatusBadge.classList.remove(
                'share-available',
                'share-reserved',
                'share-completed'
            );

            // 변경된 상태 표시
            shareStatusBadge.classList.add(statusInfo.className);

            shareStatusBadge.textContent = statusInfo.text;

            // 선택된 버튼 디자인 갱신
            shareButtons.forEach(function(button) {

                button.setAttribute(
                    'aria-pressed',
                    String(button.value === data.shareStatus)
                );

            });

        } catch (error) {

            console.error(error);

            alert('서버와 통신 중 오류가 발생했습니다.');

        } finally {

            // 버튼 다시 활성화
            shareButtons.forEach(function(button) {
                button.disabled = false;
            });

        }

    });

}

// 커뮤니티 공통 AJAX POST 요청
async function requestCommunityPost(
    form,
    failureMessage,
    formData = new FormData(form)
) {

    // 서버 요청
    const response = await fetch(form.action, {
        method: 'POST',
        credentials: 'same-origin',
        headers: {
            'Accept': 'application/json'
        },
        body: new URLSearchParams(formData)
    });

    // 비회원 또는 로그인 세션 만료
    if (response.status === 401 || response.redirected) {

        if (confirm('로그인이 필요한 서비스입니다.\n로그인 페이지로 이동하시겠습니까?')) {

            location.href = form.dataset.loginUrl
                || likeForm.dataset.loginUrl;
        }

        return null;
    }

    // JSON 응답 변환
    const data = await response.json().catch(() => null);

    // 서버 요청 실패
    if (!response.ok || !data || !data.success) {

        alert(data?.message || failureMessage);

        return null;
    }

    return data;
}
// 게시글 및 댓글 신고
{
    const reportModal =
        document.getElementById('reportModal');

    const reportForm =
        document.getElementById('reportForm');

    if (reportModal && reportForm) {

        const reportReason =
            document.getElementById('reportReason');

        const reportDetail =
            document.getElementById('reportDetail');

        const reportDetailLabel =
            document.getElementById('reportDetailLabel');

        const reportReplyNo =
            document.getElementById('reportReplyNo');

        const reportSubmitButton =
            document.getElementById('reportSubmitButton');

        const reportModalLabel =
            document.getElementById('reportModalLabel');

        // 게시글 및 댓글 신고 요청 주소
        const boardReportUrl = reportForm.action;
        const replyReportUrl = reportForm.dataset.replyUrl;

        // 중복 요청 방지
        let reportSubmitting = false;


        // 신고 내용 실시간 유효성 검사
        function updateReportValidation() {

            const isOther = reportReason.value === 'OTHER';

            const validLength = updateCharCount(reportDetail);

            const validReason = reportReason.value !== '';

            const validDetail =
                !isOther || reportDetail.value.trim() !== '';

            // 기타 사유인 경우 상세 내용 필수
            reportDetail.required = isOther;

            reportDetailLabel.textContent = isOther
                ? '상세 신고 내용 (필수)'
                : '상세 신고 내용 (선택)';

            // 모든 조건을 만족하면 신고 버튼 활성화
            reportSubmitButton.disabled =
                reportSubmitting
                || !validReason
                || !validLength
                || !validDetail;

            return validReason && validLength && validDetail;
        }


        // 신고 모달 열기
        reportModal.addEventListener('show.bs.modal', function(event) {

            const button = event.relatedTarget;

            if (!button || reportSubmitting) {

                event.preventDefault();
                return;
            }

            const reportType = button.dataset.reportType;

            // 이전 신고 입력값 초기화
            reportForm.reset();

            if (reportType === 'REPLY') {

                // 댓글 신고 설정
                reportModalLabel.textContent = '댓글 신고';

                reportForm.action = replyReportUrl;

                reportReplyNo.disabled = false;

                reportReplyNo.value = button.dataset.replyNo;

            } else {

                // 게시글 신고 설정
                reportModalLabel.textContent = '게시글 신고';

                reportForm.action = boardReportUrl;

                reportReplyNo.disabled = true;

                reportReplyNo.value = '';
            }

            updateReportValidation();
        });


        // 신고 사유 변경 시 검사
        reportReason.addEventListener(
            'change', updateReportValidation
        );

        // 신고 상세 내용 입력 시 검사
        reportDetail.addEventListener(
            'input', updateReportValidation
        );


        // 신고 처리 중 모달 닫기 방지
        reportModal.addEventListener('hide.bs.modal', function(event) {

            if (reportSubmitting) {

                event.preventDefault();
            }
        });


        // 신고 요청 (AJAX)
        reportForm.addEventListener('submit', async function(event) {

            event.preventDefault();

            // 중복 요청 및 유효성 검사
            if (reportSubmitting || !updateReportValidation()) {

                return;
            }

            if (!confirm('해당 내용을 신고하시겠습니까?')) {

                return;
            }

            reportSubmitting = true;

            reportSubmitButton.disabled = true;

            try {

                // 공통 AJAX 함수 재사용
                const data = await requestCommunityPost(
                    reportForm,
                    '신고 접수에 실패했습니다.'
                );

                if (data == null) {

                    return;
                }

                // 신고 성공 안내
                alert(data.message);

                // 모달 닫기
                reportSubmitting = false;

                bootstrap.Modal
                    .getOrCreateInstance(reportModal)
                    .hide();

            } catch (error) {

                console.error(error);

                alert('서버와 통신 중 오류가 발생했습니다.');

            } finally {

                reportSubmitting = false;

                updateReportValidation();
            }
        });
    }
}