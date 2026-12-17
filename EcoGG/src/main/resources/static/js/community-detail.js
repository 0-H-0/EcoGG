// 닉네임 앞에 장착한 명예 뱃지를 표시한다.
function renderMemberNickname(element, nickname, badgeImage) {

    if (element == null) return;

    element.replaceChildren();
    element.classList.add('member-name-with-badge');

    if (badgeImage) {
        const badge = document.createElement('img');
        badge.className = 'member-honor-badge';
        badge.src = `/images/badge/${badgeImage}`;
        badge.alt = '명예 뱃지';
        element.appendChild(badge);
    }

    element.appendChild(document.createTextNode(nickname || ''));
}

// 댓글 수정창 열기 및 닫기

function toggleReplyEdit(button) {

    let editForm;

    let replyContent;

    // 수정 버튼을 눌렀을 때

    const replyNo = button.dataset.replyNo;

    if (replyNo) {

        editForm = document.getElementById('reply-edit-' + replyNo);

        const editArea = editForm?.closest('.reply-edit-area');

        replyContent = editArea?.querySelector('.reply-content');

    }

    // 취소 버튼을 눌렀을 때

    else {

        const editArea = button.closest('.reply-edit-area');

        editForm = editArea?.querySelector('.reply-edit-form');

        replyContent = editArea?.querySelector('.reply-content');

    }

    // 수정 폼이 없으면 종료

    if (!editForm) return;

    // 수정 폼이 닫혀 있으면 열기

    if (editForm.classList.contains('d-none')) {

        editForm.classList.remove('d-none');

        replyContent?.classList.add('d-none');

    }

    // 수정 폼이 열려 있으면 닫기

    else {

        editForm.classList.add('d-none');

        replyContent?.classList.remove('d-none');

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

            data.liked ? '#dc3545' : '#17233d'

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

// 고정 댓글

const pinnedReplyArea = document.getElementById('pinnedReplyArea');

const pinnedReplyTemplate = document.getElementById('pinnedReplyTemplate');

// 답글이 속한 영역 확인

function getReplyContext(thread) {

    // 고정댓글 영역인지 확인

    const isPinned = thread.closest('#pinnedReplyArea') != null;

    // 고정댓글 또는 일반 댓글 영역 선택

    const container = isPinned ? pinnedReplyArea : replyList;

    return {

        container: container,

        isPinned: isPinned,

        // 게시글 번호: 고정댓글 영역에 값이 없으면 일반 댓글 영역의 값 사용

        boardNo: container.dataset.boardNo || replyList.dataset.boardNo,

        // 답글 조회 주소

        childReplyUrl: container.dataset.childReplyUrl
            || replyList.dataset.childReplyUrl,

        // 답글 수정 주소

        childReplyUpdateUrl: container.dataset.childReplyUpdateUrl
            || replyList.dataset.childReplyUpdateUrl,

        // 답글 삭제 주소

        childReplyDeleteUrl: container.dataset.childReplyDeleteUrl
            || replyList.dataset.childReplyDeleteUrl,

        // 관리자 여부

        isAdmin: container.dataset.adminDelete === 'true'
            || replyList.dataset.adminDelete === 'true'

    };

}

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

                data.loginMemberNo,

                data.pinnedReply?.replyNo ?? null

            );

            // 고정댓글 영역 갱신

            renderPinnedReply(data.pinnedReply);

            // 댓글 개수 갱신

            replyCount.textContent = data.replyCount;

            // 댓글 페이지 번호 갱신

            updateReplyPagination(data);

            replyInput.value = '';

            updateCharCount(replyInput);

            // 비밀댓글 체크 해제

            const secretCheckbox =

                replyInsertForm.querySelector('input[name="secretStatus"]');

            if (secretCheckbox != null) {

                secretCheckbox.checked = false;

            }

        } catch (error) {

            console.error(error);

            alert('서버와 통신 중 오류가 발생했습니다.');

        } finally {

            submitButton.disabled = false;

            replyInput.readOnly = false;

        }

    });

}

// 고정댓글 화면 갱신

function renderPinnedReply(pinnedReply) {

    // 고정댓글 영역이 없으면 종료

    if (pinnedReplyArea == null) {

        return;

    }

    // 고정된 댓글이 없으면 영역 숨기기

    if (pinnedReply == null) {

        pinnedReplyArea.replaceChildren();

        pinnedReplyArea.classList.add('d-none');

        return;

    }

    // 템플릿 존재 여부 확인

    if (pinnedReplyTemplate == null) {

        console.error('pinnedReplyTemplate을 찾을 수 없습니다.');

        return;

    }

    // 템플릿 복제

    const clone = pinnedReplyTemplate.content.cloneNode(true);

    // 비밀댓글 여부에 따라 카드 스타일과 잠금 표시 적용
    const pinnedCard = clone.querySelector('.pinned-reply-card');
    const isSecretPinnedReply = pinnedReply.secretStatus === 'Y';
    pinnedCard?.classList.toggle('secret-reply', isSecretPinnedReply);

    // 작성자 및 날짜 표시

    renderMemberNickname(

        clone.querySelector('.pinned-reply-nickname'),

        pinnedReply.memberNickname,

        pinnedReply.representativeBadgeImage

    );

    clone.querySelector('.pinned-reply-date').textContent =

        formatReplyDate(pinnedReply.createDate);

    // 수정 여부 표시

    const edited = clone.querySelector('.pinned-reply-edited');

    if (edited != null) {

        edited.classList.toggle(

            'd-none',

            pinnedReply.editedStatus !== 'Y'

        );

    }

    // 로그인 회원 번호

    const loginMemberNo =

        Number(pinnedReplyArea.dataset.loginMemberNo || 0);

    // 고정댓글 작성자 번호

    const pinnedMemberNo =

        Number(pinnedReply.memberNo || 0);

    // 게시글 작성자 번호

    const boardMemberNo =

        Number(pinnedReplyArea.dataset.boardMemberNo || 0);

    // 댓글 작성자 여부

    const isReplyOwner =

        loginMemberNo > 0

        && loginMemberNo === pinnedMemberNo;

    // 게시글 작성자 여부

    const isBoardOwner =

        loginMemberNo > 0

        && loginMemberNo === boardMemberNo;

    // 관리자 여부

    const isAdmin =

        replyList.dataset.adminDelete === 'true';

    // 비밀댓글은 작성자·게시글 작성자·관리자에게만 본문 표시
    const canViewPinnedSecret =
        !isSecretPinnedReply || isReplyOwner || isBoardOwner || isAdmin;
    const pinnedContent = clone.querySelector('.pinned-reply-content');
    const pinnedBodyBadge = clone.querySelector('.pinned-secret-body-badge');
    if (pinnedContent != null) {
        pinnedContent.textContent = pinnedReply.replyContent || '';
        pinnedContent.classList.toggle('d-none', !canViewPinnedSecret);
    }
    pinnedBodyBadge?.classList.toggle('d-none', canViewPinnedSecret);

    // 댓글 수정 폼 설정

    const editForm = clone.querySelector('.reply-edit-form');

    if (editForm != null) {

        // 댓글 번호로 수정 폼 ID 설정

        editForm.id = 'reply-edit-' + pinnedReply.replyNo;

        // 수정 폼의 댓글 번호 설정

        const replyNoInput =

            editForm.querySelector('input[name="replyNo"]');

        if (replyNoInput != null) {

            replyNoInput.value = pinnedReply.replyNo;

        }

        // 기존 댓글 내용 입력

        const editInput =

            editForm.querySelector('textarea[name="replyContent"]');

        if (editInput != null) {

            editInput.value = pinnedReply.replyContent || '';

            updateCharCount(editInput);

        }

        // 기존 비밀댓글 설정 반영

        const secretCheckbox =

            editForm.querySelector('input[name="secretStatus"]');

        if (secretCheckbox != null) {

            secretCheckbox.checked =

                pinnedReply.secretStatus === 'Y';

        }

    }

    // 댓글 작성자 전용 수정 버튼 설정

    const editButton =

        clone.querySelector('.reply-edit-button');

    if (editButton != null) {

        editButton.dataset.replyNo = pinnedReply.replyNo;

        editButton.classList.toggle(

            'd-none',

            !isReplyOwner

        );

    }

    // 댓글 삭제 폼 설정

    const deleteForm =

        clone.querySelector('.reply-delete-form');

    if (deleteForm != null) {

        // 삭제할 댓글 번호 설정

        const deleteReplyNo =

            deleteForm.querySelector('input[name="replyNo"]');

        if (deleteReplyNo != null) {

            deleteReplyNo.value = pinnedReply.replyNo;

        }

        // 작성자 또는 관리자에게 삭제 버튼 표시

        deleteForm.classList.toggle(

            'd-none',

            !(isReplyOwner || isAdmin)

        );

    }

    // 게시글 작성자에게만 핀 버튼 표시

    const pinButton =

        clone.querySelector('.reply-pin-button');

    if (pinButton != null) {

        pinButton.classList.toggle(

            'd-none',

            !isBoardOwner

        );

        updateReplyPinButton(

            pinButton,

            pinnedReply.replyNo,

            pinnedReply.replyNo

        );

    }

    // 고정댓글 답글 영역 설정

    const thread = clone.querySelector('.reply-thread');

    if (thread != null) {

        // 부모 댓글 번호 설정

        thread.dataset.parentReplyNo = pinnedReply.replyNo;

        // 답글 개수 표시

        const childReplyCount =

            thread.querySelector('.child-reply-count');

        const count = Number(pinnedReply.childReplyCount || 0);

        if (childReplyCount != null) {

            childReplyCount.textContent = count;

        }

        // 답글이 없으면 목록 보기 버튼 숨기기

        const toggleButton =

            thread.querySelector('.child-reply-toggle');

        if (toggleButton != null) {

            toggleButton.classList.toggle('d-none', count === 0);

        }

        // 답글 등록 폼의 부모 댓글 번호 설정

        const parentReplyInput =

            thread.querySelector('input[name="parentReplyNo"]');

        if (parentReplyInput != null) {

            parentReplyInput.value = pinnedReply.replyNo;

        }

        // 새로 렌더링된 답글 목록 초기화

        const childList =

            thread.querySelector('.child-reply-list');

        if (childList != null) {

            childList.dataset.loaded = 'false';

            childList.dataset.loadedCount = '0';

            delete childList.dataset.nextPage;

        }

    }

    // 기존 내용 제거 후 새로운 고정댓글 표시

    pinnedReplyArea.replaceChildren(clone);

    pinnedReplyArea.classList.remove('d-none');

}

// 일반 댓글의 핀 버튼 상태 갱신

function updateReplyPinButton(button, replyNo, pinnedReplyNo) {

    // 현재 댓글이 고정된 댓글인지 확인

    const isPinned = pinnedReplyNo != null

        && Number(replyNo) === Number(pinnedReplyNo);

    // 댓글 번호 설정

    button.dataset.replyNo = replyNo;

    // 고정 상태에 따른 클래스 변경

    button.classList.toggle('is-pinned', isPinned);

    // 버튼 설명 변경

    button.title = isPinned ? '고정 해제' : '댓글 고정';

    button.setAttribute(

        'aria-label',

        isPinned ? '고정 해제' : '댓글 고정'

    );

    // 접근성을 위한 현재 상태 표시

    button.setAttribute(

        'aria-pressed',

        String(isPinned)

    );

}

// 댓글 목록 갱신

function renderReplyList(replies, loginMemberNo, pinnedReplyNo = null) {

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

        // 비밀댓글 여부에 따라 잠금 표시 및 카드 스타일 적용
        const replyItem = clone.querySelector('.reply-item');
        const isSecretReply = reply.secretStatus === 'Y';
        replyItem?.classList.toggle('secret-reply', isSecretReply);

        // 답글 영역 가져오기

        const replyThread = clone.querySelector('.reply-thread');

        if (replyThread != null) {

            // 답글 영역에 부모 댓글 번호 설정

            replyThread.dataset.parentReplyNo = reply.replyNo;

            // 답글 관련 버튼에도 부모 댓글 번호 설정

            replyThread.querySelectorAll('[data-parent-reply-no]')

                .forEach(function(button) {

                    button.dataset.parentReplyNo = reply.replyNo;

                });

            // 답글 개수 표시

            const childReplyCount =

                replyThread.querySelector('.child-reply-count');

            const childReplyToggle =

                replyThread.querySelector('.child-reply-toggle');

            const count = Number(reply.childReplyCount ?? 0);

            if (childReplyCount != null) {

                childReplyCount.textContent = count;

            }

            // 답글이 없으면 보기 버튼 숨기기

            if (childReplyToggle != null) {

                childReplyToggle.classList.toggle('d-none', count === 0);

            }

            // 답글 등록 폼에 부모 댓글 번호 설정

            const parentReplyInput =

                replyThread.querySelector('input[name="parentReplyNo"]');

            if (parentReplyInput != null) {

                parentReplyInput.value = reply.replyNo;

            }

        }

        renderMemberNickname(

            clone.querySelector('.reply-nickname'),

            reply.memberNickname,

            reply.representativeBadgeImage

        );

        clone.querySelector('.reply-date').textContent =

            formatReplyDate(reply.createDate)

            + (reply.editedStatus === 'Y' ? ' (수정됨) ' : '');

        const viewerNo = Number(loginMemberNo || 0);
        const replyAuthorNo = Number(reply.memberNo || 0);
        const boardAuthorNo = Number(pinnedReplyArea?.dataset.boardMemberNo || 0);
        const canViewSecret = !isSecretReply || (viewerNo > 0 &&
            (viewerNo === replyAuthorNo || viewerNo === boardAuthorNo ||
             replyList.dataset.adminDelete === 'true'));
        const replyContent = clone.querySelector('.reply-content');
        const secretBodyBadge = clone.querySelector('.secret-reply-body-badge');
        replyContent.textContent = reply.replyContent || '';
        replyContent.classList.toggle('d-none', !canViewSecret);
        secretBodyBadge?.classList.toggle('d-none', canViewSecret);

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

            // 기존 댓글의 비밀댓글 설정 반영

            const editSecretCheckbox =

                clone.querySelector('.reply-edit-form input[name="secretStatus"]');

            editSecretCheckbox.checked = reply.secretStatus === 'Y';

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

            clone.querySelector('.reply-edit-form')?.remove();

        } else {

            // 일반 회원은 타인의 댓글 관리 영역 제거

            ownerActions.remove();

        }

        // 고정댓글 핀 버튼 상태 설정

        const pinButton = clone.querySelector('.reply-pin-button');

        if (pinButton != null) {

            updateReplyPinButton(

                pinButton,

                reply.replyNo,

                pinnedReplyNo

            );

        }

        // 댓글 목록에 추가

        replyList.appendChild(clone);

    });

}

// 고정댓글 설정 및 해제 (AJAX)

document.addEventListener('click', async function(event) {

    // 클릭한 요소가 핀 버튼인지 확인

    const button = event.target.closest('.reply-pin-button');

    if (button == null) {

        return;

    }

    // 기본 동작 방지

    event.preventDefault();

    // 중복 클릭 방지

    if (button.disabled) {

        return;

    }

    // 고정댓글 요청 주소 및 게시글 번호

    const pinUrl = pinnedReplyArea.dataset.pinUrl;

    const boardNo = pinnedReplyArea.dataset.boardNo;

    const replyNo = button.dataset.replyNo;

    // 요청 정보 확인

    if (!pinUrl || !boardNo || !replyNo) {

        alert('고정댓글 정보를 확인할 수 없습니다.');

        return;

    }

    // 요청할 데이터 생성

    const formData = new URLSearchParams();

    formData.set('boardNo', boardNo);

    formData.set('replyNo', replyNo);

    // 현재 댓글 페이지 번호 유지

    const currentUrl = new URL(window.location.href);

    formData.set(

        'replyPage',

        currentUrl.searchParams.get('replyPage') || '1'

    );

    // Spring Security CSRF 토큰이 존재하는 경우 전달

    const csrfInput = document.querySelector('input[name="_csrf"]');

    if (csrfInput != null) {

        formData.set('_csrf', csrfInput.value);

    }

    button.disabled = true;

    try {

        // 서버에 고정댓글 요청

        const response = await fetch(pinUrl, {

            method: 'POST',

            credentials: 'same-origin',

            headers: {

                'Accept': 'application/json',

                'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8'

            },

            body: formData.toString()

        });

        // 로그인 세션 만료 확인

        if (response.status === 401 || response.redirected) {

            if (confirm('로그인이 필요한 서비스입니다.\n로그인 페이지로 이동하시겠습니까?')) {

                location.href = likeForm.dataset.loginUrl;

            }

            return;

        }

        // 서버 응답 JSON 변환

        const data = await response.json().catch(() => null);

        // 요청 실패 확인

        if (!response.ok || !data || !data.success) {

            alert(data?.message || '고정댓글 변경에 실패했습니다.');

            return;

        }

        // 일반 댓글 목록 갱신

        renderReplyList(

            data.replyList,

            data.loginMemberNo,

            data.pinnedReply?.replyNo ?? null

        );

        // 고정댓글 영역 갱신

        renderPinnedReply(data.pinnedReply);

        // 댓글 개수 갱신

        replyCount.textContent = data.replyCount;

        // 페이지 번호 갱신

        updateReplyPagination(data);

    } catch (error) {

        console.error(error);

        alert('서버와 통신 중 오류가 발생했습니다.');

    } finally {

        // 기존 버튼이 화면에 남아 있다면 다시 활성화

        if (button.isConnected) {

            button.disabled = false;

        }

    }

});

// 답글 보기 및 더보기 버튼 처리

document.addEventListener('click', async function(event) {

    // 클릭한 요소가 답글 보기 버튼인지 확인

    const toggleButton = event.target.closest('.child-reply-toggle');

    if (toggleButton != null) {

        const thread = toggleButton.closest('.reply-thread');

        const childList = thread.querySelector('.child-reply-list');

        // 답글 영역 열기 및 닫기

        childList.classList.toggle('d-none');

        // 이미 한 번 조회했다면 다시 요청하지 않음

        if (childList.dataset.loaded === 'true'

            || childList.classList.contains('d-none')) {

            return;

        }

        // 첫 페이지 답글 조회

        await loadChildReplies(thread, 1);

        return;

    }

    // 답글 더보기 버튼인지 확인

    const moreButton = event.target.closest('.child-reply-more');

    if (moreButton != null) {

        const thread = moreButton.closest('.reply-thread');

        const childList = thread.querySelector('.child-reply-list');

        // 다음 페이지 번호 가져오기

        const nextPage = Number(childList.dataset.nextPage || 2);

        // 다음 답글 조회

        await loadChildReplies(thread, nextPage);

    }

});

// 답글 목록 AJAX 조회

async function loadChildReplies(thread, page) {

    const childList = thread.querySelector('.child-reply-list');

    // 답글이 속한 영역 정보

    const context = getReplyContext(thread);

    // 이미 조회 중이면 중복 요청 방지

    if (childList.dataset.loading === 'true') {

        return;

    }

    childList.dataset.loading = 'true';

    const moreButton =

        childList.querySelector('.child-reply-more');

    if (moreButton != null) {

        moreButton.disabled = true;

    }

    try {

        // 답글 조회 주소 생성

        const url = new URL(

            context.childReplyUrl,

            window.location.origin

        );

        // 서버에 전달할 조회 조건

        url.searchParams.set('boardNo', context.boardNo);

        url.searchParams.set('parentReplyNo', thread.dataset.parentReplyNo);

        url.searchParams.set('page', page);

        // GET 방식으로 답글 조회 요청

        const response = await fetch(url, {

            method: 'GET',

            credentials: 'same-origin',

            headers: {

                'Accept': 'application/json'

            }

        });

        // JSON 응답 변환

        const data = await response.json().catch(() => null);

        // 조회 실패 확인

        if (!response.ok || data == null || !data.success) {

            throw new Error(data?.message || '답글 조회에 실패했습니다.');

        }

        // 첫 페이지라면 기존 목록 초기화

        if (page === 1) {

            childList.replaceChildren();

            childList.dataset.loadedCount = '0';

        }

        // 이전 더보기 버튼 제거

        const oldMoreButton =

            childList.querySelector('.child-reply-more');

        if (oldMoreButton != null) {

            oldMoreButton.remove();

        }

        // 조회된 답글 목록 출력

        const children = data.replyList || [];

        children.forEach(function(reply) {

            const item = document.createElement('div');

            item.className = 'border-start ps-3 py-2 child-reply-item';

            const isSecretChildReply = reply.secretStatus === 'Y';
            item.classList.toggle('secret-reply', isSecretChildReply);

            // 답글 작성자 및 작성일

            const header = document.createElement('div');

            header.className = 'd-flex justify-content-between align-items-center';

            const nickname = document.createElement('strong');

            renderMemberNickname(

                nickname,

                reply.memberNickname,

                reply.representativeBadgeImage

            );

            const date = document.createElement('span');

            date.className = 'text-muted small';

            date.textContent =

                formatReplyDate(reply.createDate)

                + (reply.editedStatus === 'Y' ? ' (수정됨)' : '');

            header.append(nickname, date);

            // 답글 내용

            const content = document.createElement('div');

            content.className = 'mt-2 secret-reply-content';

            content.style.whiteSpace = 'pre-wrap';

            // 로그인 회원 번호는 페이지의 세션 데이터 속성을 우선 사용한다.
            // API 응답의 loginMemberNo가 누락되더라도 작성자 권한 판정이 가능하다.
            const loginMemberNo = Number(
                pinnedReplyArea?.dataset.loginMemberNo || data.loginMemberNo || 0
            );
            const replyMemberNo = Number(reply.memberNo || 0);
            const boardMemberNo = Number(pinnedReplyArea?.dataset.boardMemberNo || 0);
            const canViewChildSecret = !isSecretChildReply || (loginMemberNo > 0 &&
                (loginMemberNo === replyMemberNo || loginMemberNo === boardMemberNo || context.isAdmin));

            // 실제 본문 또는 비밀댓글 안내 중 하나만 본문 위치에 넣는다.
            let bodyElement = content;

            if (isSecretChildReply && !canViewChildSecret) {
                const secretBodyBadge = document.createElement('span');
                secretBodyBadge.className = 'secret-reply-badge secret-reply-body-badge mt-2';
                secretBodyBadge.innerHTML = `
                    <svg viewBox="0 0 24 24" aria-hidden="true"><rect x="5" y="10" width="14" height="11" rx="2"></rect><path d="M8 10V7a4 4 0 0 1 8 0v3"></path></svg>
                    비밀댓글
                `;
                bodyElement = secretBodyBadge;
            } else {
                content.textContent = reply.replyContent || '';
            }

            // 답글 수정·삭제 버튼 영역

            const actionArea = document.createElement('div');

            actionArea.className = 'd-flex justify-content-end gap-2 mt-2';

            // 신고 가능한 게시판의 다른 회원 답글에만 신고 버튼 표시
            const reportEnabled =
                pinnedReplyArea?.dataset.reportEnabled === 'true'
                || replyList?.dataset.reportEnabled === 'true';

            if (reportEnabled && loginMemberNo > 0 && replyMemberNo !== loginMemberNo) {
                const reportButton = document.createElement('button');

                reportButton.type = 'button';
                reportButton.className = 'detail-action-btn report-action reply-report-button';
                reportButton.title = '답글 신고';
                reportButton.setAttribute('aria-label', '답글 신고');
                reportButton.dataset.bsToggle = 'modal';
                reportButton.dataset.bsTarget = '#reportModal';
                reportButton.dataset.reportType = 'REPLY';
                reportButton.dataset.replyNo = reply.replyNo;

                reportButton.innerHTML = `
                    <svg xmlns="http://www.w3.org/2000/svg"
                         width="18" height="18" viewBox="0 0 24 24"
                         fill="none" stroke="currentColor" stroke-width="1.8"
                         stroke-linecap="round" stroke-linejoin="round"
                         aria-hidden="true">
                        <path d="M4 22V4" />
                        <path d="M4 4c5-4 11 4 16 0v12c-5 4-11-4-16 0" />
                    </svg>
                `;

                actionArea.appendChild(reportButton);
            }

            // 현재 로그인 회원 번호와 답글 작성자 번호는 위에서 확인함

            // 답글 작성자 여부

            const isWriter =

                loginMemberNo > 0 && replyMemberNo === loginMemberNo;

            // 관리자 여부

            const isAdmin = context.isAdmin;

            // 작성자에게만 수정 아이콘 버튼 표시
            if (isWriter) {

                const editButton = document.createElement('button');

                editButton.type = 'button';

                editButton.className =
                    'detail-action-btn edit-action child-reply-edit-button';

                editButton.dataset.replyNo = reply.replyNo;

                editButton.title = '답글 수정';
                editButton.setAttribute('aria-label', '답글 수정');

                // 수정 아이콘
                editButton.innerHTML = `
			        <svg xmlns="http://www.w3.org/2000/svg"
			             width="18" height="18"
			             viewBox="0 0 24 24"
			             fill="none"
			             stroke="currentColor"
			             stroke-width="1.8"
			             stroke-linecap="round"
			             stroke-linejoin="round"
			             aria-hidden="true">
			            <path d="M12 20h9" />
			            <path d="M16.5 3.5a2.1 2.1 0 0 1 3 3L8 18l-4 1 1-4Z" />
			        </svg>
			    `;

                actionArea.appendChild(editButton);

            }
			
            // 작성자 또는 관리자에게 삭제 아이콘 버튼 표시
            if (isWriter || isAdmin) {

                const deleteButton = document.createElement('button');

                deleteButton.type = 'button';

                deleteButton.className =
                    'detail-action-btn delete-action child-reply-delete-button';

                deleteButton.dataset.replyNo = reply.replyNo;

                deleteButton.title = '답글 삭제';
                deleteButton.setAttribute('aria-label', '답글 삭제');

                // 삭제 아이콘
                deleteButton.innerHTML = `
			        <svg xmlns="http://www.w3.org/2000/svg"
			             width="18" height="18"
			             viewBox="0 0 24 24"
			             fill="none"
			             stroke="currentColor"
			             stroke-width="1.8"
			             stroke-linecap="round"
			             stroke-linejoin="round"
			             aria-hidden="true">
			            <path d="M3 6h18" />
			            <path d="M8 6V4h8v2" />
			            <path d="m19 6-1 14H6L5 6" />
			            <path d="M10 11v5" />
			            <path d="M14 11v5" />
			        </svg>
			    `;

                actionArea.appendChild(deleteButton);

            }
			
            // 답글 화면에 추가: 헤더 다음에 권한에 맞는 본문 요소를 한 번만 추가

            item.append(header, bodyElement);

            if (actionArea.children.length > 0) {

                item.appendChild(actionArea);

            }

            // 답글 작성자에게만 수정 입력 폼 생성

            if (isWriter) {

                const editForm = document.createElement('form');

                editForm.className = 'child-reply-edit-form d-none mt-2';

                // 수정 요청 주소 및 전송 방식 설정

                editForm.method = 'post';

                editForm.action = context.childReplyUpdateUrl;

                // 현재 일반 댓글 페이지 번호

                const currentReplyPage =

                    new URLSearchParams(window.location.search).get('replyPage') || '1';

                // 서버에 전달할 숨겨진 데이터

                const hiddenValues = {

                    replyNo: reply.replyNo,

                    boardNo: context.boardNo,

                    parentReplyNo: thread.dataset.parentReplyNo,

                    replyPage: currentReplyPage

                };

                // 숨겨진 input 생성

                Object.entries(hiddenValues).forEach(function(entry) {

                    const input = document.createElement('input');

                    input.type = 'hidden';

                    input.name = entry[0];

                    input.value = entry[1];

                    editForm.appendChild(input);

                });

                // 답글 수정 내용 입력창

                const editInput = document.createElement('textarea');

                editInput.name = 'replyContent';

                editInput.className = 'form-control';

                editInput.rows = 3;

                editInput.dataset.maxLength = '1000';

                editInput.required = true;

                // 기존 답글 내용 미리 입력

                editInput.value = reply.replyContent || '';

                // 글자 수 표시

                const charCount = document.createElement('div');

                charCount.className = 'char-count';

                charCount.innerHTML = '<span>0</span> / 1,000자';

                // 비밀댓글 설정 영역

                const secretArea = document.createElement('div');

                secretArea.className = 'd-flex align-items-center gap-2 mt-2';

                // 체크박스 라벨

                const secretLabel = document.createElement('label');

                secretLabel.className =

                    'form-check-label d-inline-flex align-items-center gap-2';

                // 체크박스

                const secretCheckbox = document.createElement('input');

                secretCheckbox.type = 'checkbox';

                secretCheckbox.name = 'secretStatus';

                secretCheckbox.value = 'Y';

                secretCheckbox.className = 'form-check-input mt-0';

                // 기존 답글이 비밀댓글이면 체크

                secretCheckbox.checked = reply.secretStatus === 'Y';

                // 라벨 글자

                const secretText = document.createElement('span');

                secretText.textContent = '비밀댓글';

                secretLabel.append(secretCheckbox, secretText);

                // 안내 문구

                const secretInfo = document.createElement('small');

                secretInfo.className = 'text-muted';

                secretInfo.textContent =

                    '작성자, 게시글 작성자, 관리자만 볼 수 있습니다.';

                secretArea.append(secretLabel, secretInfo);

                // 수정 및 취소 버튼 영역

                const buttonArea = document.createElement('div');

                buttonArea.className =

                    'd-flex justify-content-end gap-2 mt-2';

                // 수정 완료 버튼

                const saveButton = document.createElement('button');

                saveButton.type = 'button';

                saveButton.className =

                    'btn btn-primary btn-sm child-reply-edit-save';

                saveButton.textContent = '수정 완료';

                // 취소 버튼

                const cancelButton = document.createElement('button');

                cancelButton.type = 'button';

                cancelButton.className =

                    'btn btn-secondary btn-sm child-reply-edit-cancel';

                cancelButton.textContent = '취소';

                buttonArea.append(saveButton, cancelButton);

                editForm.append(editInput, charCount, secretArea, buttonArea);

                item.appendChild(editForm);

            }

            childList.appendChild(item);

        });

        // 지금까지 불러온 답글 개수

        const loadedCount =

            Number(childList.dataset.loadedCount || 0) + children.length;

        childList.dataset.loadedCount = loadedCount;

        // 다음 페이지 번호 저장

        childList.dataset.nextPage = page + 1;

        // 답글 총 개수 확인

        const countElement =

            thread.querySelector('.child-reply-count');

        const totalCount = Number(countElement.textContent || 0);

        // 10개를 가져왔고 아직 남은 답글이 있다면 더보기 버튼 표시

        if (children.length === 10 && loadedCount < totalCount) {

            const nextButton = document.createElement('button');

            nextButton.type = 'button';

            nextButton.className = 'child-reply-more btn btn-link btn-sm p-0 mt-2';

            nextButton.textContent = '답글 더보기';

            childList.appendChild(nextButton);

        }

        // 최초 조회 완료 표시

        childList.dataset.loaded = 'true';

    } catch (error) {

        console.error(error);

        alert(error.message || '답글 조회 중 오류가 발생했습니다.');

    } finally {

        // 답글 조회 상태 해제

        childList.dataset.loading = 'false';

        // 조회 실패 후에도 다시 시도할 수 있도록 버튼 활성화

        const currentMoreButton =

            childList.querySelector('.child-reply-more');

        if (currentMoreButton != null) {

            currentMoreButton.disabled = false;

        }

    }

}

// 답글 수정 버튼 및 취소 버튼 처리

document.addEventListener('click', function(event) {

    // 수정 버튼 클릭

    const editButton =

        event.target.closest('.child-reply-edit-button');

    if (editButton != null) {

        const item = editButton.closest('.child-reply-item');

        const editForm =

            item.querySelector('.child-reply-edit-form');

        // 현재 답글이 속한 영역 확인

        const context = getReplyContext(editButton.closest('.reply-thread'));

        // 같은 영역의 다른 답글 수정창 닫기

        context.container.querySelectorAll('.child-reply-edit-form')

            .forEach(function(form) {

                if (form !== editForm) {

                    form.classList.add('d-none');

                }

            });

        // 선택한 답글 수정창 열기 또는 닫기

        editForm.classList.toggle('d-none');

        if (!editForm.classList.contains('d-none')) {

            const editInput =

                editForm.querySelector('textarea[name="replyContent"]');

            updateCharCount(editInput);

            editInput.focus();

        }

        return;

    }

    // 취소 버튼 클릭

    const cancelButton =

        event.target.closest('.child-reply-edit-cancel');

    if (cancelButton != null) {

        const editForm =

            cancelButton.closest('.child-reply-edit-form');

        editForm.classList.add('d-none');

    }

});

// 답글 삭제 (AJAX)

document.addEventListener('click', async function(event) {

    // 삭제 버튼 클릭 확인

    const deleteButton =

        event.target.closest('.child-reply-delete-button');

    if (deleteButton == null) {

        return;

    }

    // 삭제 확인

    if (!confirm('답글을 삭제하시겠습니까?')) {

        return;

    }

    // 중복 요청 방지

    if (deleteButton.disabled) {

        return;

    }

    deleteButton.disabled = true;

    // 삭제할 답글이 속한 영역 가져오기

    const item = deleteButton.closest('.child-reply-item');

    const childList = item.closest('.child-reply-list');

    const thread = childList.closest('.reply-thread');

    // 답글이 속한 영역 정보 (고정댓글 / 일반 댓글)

    const context = getReplyContext(thread);

    // 부모 댓글 번호

    const parentReplyNo = thread.dataset.parentReplyNo;

    // 현재까지 불러온 페이지 수 기억

    const loadedPages = Math.max(

        1,

        Math.ceil(Number(childList.dataset.loadedCount || 0) / 10)

    );

    try {

        // 삭제 요청용 폼 생성

        const deleteForm = document.createElement('form');

        deleteForm.method = 'post';

        deleteForm.action = context.childReplyDeleteUrl;

        // 현재 일반 댓글 페이지 번호

        const replyPage =

            new URLSearchParams(window.location.search)

                .get('replyPage') || '1';

        // 서버에 전달할 데이터

        const formData = new FormData();

        formData.set('replyNo', deleteButton.dataset.replyNo);

        formData.set('boardNo', context.boardNo);

        formData.set('replyPage', replyPage);

        // 답글 삭제 요청

        const data = await requestCommunityPost(

            deleteForm,

            '답글 삭제에 실패했습니다.',

            formData

        );

        if (data == null) {

            return;

        }

        // 전체 댓글 개수 갱신

        replyCount.textContent = data.replyCount;

        // 댓글 페이지 정보 갱신

        updateReplyPagination(data);

        // 부모 댓글의 최신 정보 찾기
        // 고정댓글은 replyList가 아닌 pinnedReply에 포함됨

        const parentReply = context.isPinned
            ? data.pinnedReply
            : (data.replyList || []).find(function(reply) {
                return Number(reply.replyNo) === Number(parentReplyNo);
            });

        // 부모 댓글의 답글 개수 갱신

        const childCount =

            thread.querySelector('.child-reply-count');

        if (parentReply != null) {

            const count = Number(parentReply.childReplyCount || 0);

            childCount.textContent = count;

            // 답글 개수에 따라 보기 버튼 표시

            const toggleButton =

                thread.querySelector('.child-reply-toggle');

            if (toggleButton != null) {

                toggleButton.classList.toggle('d-none', count === 0);

            }

        }

        // 삭제 성공 메시지

        alert(data.message || '답글이 삭제되었습니다.');

        // 새로운 답글 개수에 맞춰 조회할 페이지 수 계산

        const remainingCount =

            Number(childCount.textContent || 0);

        const reloadPages = Math.max(

            1,

            Math.min(

                loadedPages,

                Math.ceil(remainingCount / 10) || 1

            )

        );

        // 기존 답글 목록 초기화

        childList.replaceChildren();

        childList.dataset.loaded = 'false';

        childList.dataset.loadedCount = '0';

        delete childList.dataset.nextPage;

        // 삭제된 답글을 제외하고 목록 다시 조회

        for (let page = 1;page <= reloadPages;page++) {

            await loadChildReplies(thread, page);

        }

    } catch (error) {

        console.error(error);

        alert('답글 삭제 중 오류가 발생했습니다.');

    } finally {

        deleteButton.disabled = false;

    }

});

// 답글 수정 완료 (AJAX)

document.addEventListener('click', async function(event) {

    // 수정 완료 버튼인지 확인

    const saveButton =

        event.target.closest('.child-reply-edit-save');

    if (saveButton == null) {

        return;

    }

    // 해당 답글의 수정 폼 가져오기

    const form = saveButton.closest('.child-reply-edit-form');

    const editInput =

        form.querySelector('textarea[name="replyContent"]');

    // 내용 검사

    if (editInput.value.trim() === '') {

        alert('답글 내용을 입력해주세요.');

        editInput.focus();

        return;

    }

    if (!updateCharCount(editInput)) {

        alert('답글은 1,000자 이하로 입력해주세요.');

        editInput.focus();

        return;

    }

    // 중복 요청 방지

    if (saveButton.disabled) {

        return;

    }

    saveButton.disabled = true;

    editInput.readOnly = true;

    // 부모 댓글과 답글 목록 영역 가져오기

    const thread = form.closest('.reply-thread');

    const childList = thread.querySelector('.child-reply-list');

    // 현재 화면에 불러온 답글 페이지 수 보관

    const loadedPages = Math.max(

        1,

        Math.ceil(Number(childList.dataset.loadedCount || 0) / 10)

    );

    try {

        // 답글 수정 요청

        const data = await requestCommunityPost(

            form,

            '답글 수정에 실패했습니다.'

        );

        if (data == null) {

            return;

        }

        // 기존 답글 목록 초기화

        childList.replaceChildren();

        childList.dataset.loaded = 'false';

        childList.dataset.loadedCount = '0';

        delete childList.dataset.nextPage;

        // 기존에 열어둔 페이지까지 다시 조회

        for (let page = 1;page <= loadedPages;page++) {

            await loadChildReplies(thread, page);

        }

    } catch (error) {

        console.error(error);

        alert('답글 수정 중 오류가 발생했습니다.');

    } finally {

        saveButton.disabled = false;

        editInput.readOnly = false;

    }

});

// 답글 작성 버튼 클릭 처리

document.addEventListener('click', function(event) {

    // 클릭한 요소가 답글 작성 버튼인지 확인

    const writeButton =

        event.target.closest('.child-reply-write-toggle');

    if (writeButton == null) {

        return;

    }

    // 해당 버튼이 속한 답글 영역 가져오기

    const replyThread = writeButton.closest('.reply-thread');

    if (replyThread == null) {

        return;

    }

    // 해당 댓글의 답글 작성 폼 가져오기

    const insertForm =

        replyThread.querySelector('.child-reply-insert-form');

    if (insertForm == null) {

        return;

    }

    // 답글이 속한 영역 확인

    const context = getReplyContext(replyThread);

    // 같은 영역의 다른 답글 작성 폼 닫기

    const allInsertForms =

        context.container.querySelectorAll('.child-reply-insert-form');

    allInsertForms.forEach(function(form) {

        // 지금 클릭한 댓글의 폼은 제외

        if (form !== insertForm) {

            form.classList.add('d-none');

        }

    });

    // 선택한 댓글의 답글 작성 폼 열기 및 닫기

    insertForm.classList.toggle('d-none');

    // 폼이 열렸다면 입력창에 커서 이동

    if (!insertForm.classList.contains('d-none')) {

        const replyInput =

            insertForm.querySelector('textarea[name="replyContent"]');

        if (replyInput != null) {

            replyInput.focus();

        }

    }

});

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

document.addEventListener('submit', async function(event) {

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

            data.loginMemberNo,

            data.pinnedReply?.replyNo ?? null

        );

        // 고정댓글 영역 갱신

        renderPinnedReply(data.pinnedReply);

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

document.addEventListener('submit', async function(event) {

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

            data.loginMemberNo,

            data.pinnedReply?.replyNo ?? null

        );

        // 고정댓글 영역 갱신

        renderPinnedReply(data.pinnedReply);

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

// 답글 등록 (AJAX)

document.addEventListener('submit', async function(event) {

    const form = event.target;

    // 답글 등록 폼인지 확인

    if (!form.classList.contains('child-reply-insert-form')) {

        return;

    }

    // 기본 form 제출 방지

    event.preventDefault();

    const submitButton =

        form.querySelector('button[type="submit"]');

    const replyInput =

        form.querySelector('textarea[name="replyContent"]');

    // 댓글 내용 검사

    if (replyInput.value.trim() === '') {

        alert('답글 내용을 입력해주세요.');

        replyInput.focus();

        return;

    }

    if (!updateCharCount(replyInput)) {

        alert('답글은 1,000자 이하로 입력해주세요.');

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

        // 기존 공통 AJAX 요청 함수 사용

        const data = await requestCommunityPost(

            form,

            '답글 등록에 실패했습니다.'

        );

        if (data == null) {

            return;

        }

        // 전체 댓글 개수 갱신

        replyCount.textContent = data.replyCount;

        // 댓글 페이지 정보 갱신

        updateReplyPagination(data);

        // 현재 답글의 부모 댓글 영역 가져오기

        const thread = form.closest('.reply-thread');

        // 답글이 속한 영역 정보 (고정댓글 / 일반 댓글)

        const context = getReplyContext(thread);

        // 부모 댓글의 답글 개수 찾기

        const childCount =

            thread.querySelector('.child-reply-count');

        // 서버에서 갱신된 부모 댓글 정보 찾기

        const parentReplyNo =

            form.querySelector('input[name="parentReplyNo"]').value;

        const parentReply = context.isPinned
            ? data.pinnedReply
            : (data.replyList || []).find(function(reply) {
                return Number(reply.replyNo) === Number(parentReplyNo);
            });

        // 답글 개수 갱신

        if (parentReply != null) {

            const count = Number(parentReply.childReplyCount || 0);

            childCount.textContent = count;

            // 답글 개수에 따라 보기 버튼 표시

            const toggleButton =

                thread.querySelector('.child-reply-toggle');

            if (toggleButton != null) {

                toggleButton.classList.toggle('d-none', count === 0);

            }

        }

        // 입력 내용 초기화

        replyInput.value = '';

        updateCharCount(replyInput);

        // 비밀댓글 체크 해제

        const secretCheckbox =

            form.querySelector('input[name="secretStatus"]');

        if (secretCheckbox != null) {

            secretCheckbox.checked = false;

        }

        // 답글 입력 폼 닫기

        form.classList.add('d-none');

        // 답글 목록 초기화 후 첫 페이지 다시 조회

        const childList =

            thread.querySelector('.child-reply-list');

        childList.replaceChildren();

        childList.dataset.loaded = 'false';

        childList.dataset.loadedCount = '0';

        delete childList.dataset.nextPage;

        // 답글 목록 펼치기

        childList.classList.remove('d-none');

        // 최신 답글 목록 조회

        await loadChildReplies(thread, 1);

    } catch (error) {

        console.error(error);

        alert('답글 등록 중 오류가 발생했습니다.');

    } finally {

        submitButton.disabled = false;

        replyInput.readOnly = false;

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