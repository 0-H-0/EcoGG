// 문자열 글자 수 계산
function getCharLength(value) {
    return Array.from(value).length;
}

// 입력창 글자 수 표시 및 초과 여부 검사
function updateCharCount(input) {

    const maxLength = Number(input.dataset.maxLength);
    const currentLength = getCharLength(input.value);

    // 입력창이 속한 폼에서 글자 수 표시 영역 찾기
    const countArea =
        input.closest('form').querySelector('.char-count');

    // 글자 수 표시 영역 안의 숫자 요소 찾기
    const countText = countArea.querySelector('span');

    // 현재 글자 수 표시
    countText.textContent = currentLength.toLocaleString();

    // 최대 글자 수 초과 여부
    const isOver = currentLength > maxLength;

    // 입력창과 글자 수 표시 영역에 초과 스타일 적용
    input.classList.toggle('is-over', isOver);
    countArea.classList.toggle('is-over', isOver);

    return !isOver;
}
// 게시글 제목 입력창 가져오기
const boardTitleInput = document.getElementById('boardTitle');

// 게시글 등록 및 수정 페이지
if (boardTitleInput) {

    const boardForm = boardTitleInput.form;

    // 최초 제목 글자 수 표시
    updateCharCount(boardTitleInput);

    // 제목 글자 수 실시간 표시
    boardTitleInput.addEventListener('input', function() {

        updateCharCount(boardTitleInput);
    });

    // 게시글 제목 유효성 검사
    boardForm.addEventListener('submit', function(event) {

        if (boardTitleInput.value.trim() === '') {

            event.preventDefault();

            alert('게시글 제목을 입력해주세요.');

            boardTitleInput.focus();

            return;
        }

        if (!updateCharCount(boardTitleInput)) {

            event.preventDefault();

            alert('게시글 제목은 200자 이하로 입력해주세요.');

            boardTitleInput.focus();

            return;
        }
    });
}


// 나눔게시판 지역 선택창 표시 및 숨김
{
    const categoryInput = document.getElementById('categoryNo');
    const regionGroup = document.getElementById('shareRegionGroup');
    const regionInput = document.getElementById('boardRegion');

    if (categoryInput && regionGroup && regionInput) {

        function updateRegionVisibility() {

            const isShareBoard = categoryInput.value === '3';

            regionGroup.hidden = !isShareBoard;
            regionInput.disabled = !isShareBoard;
        }

        // 카테고리 변경 시 실행
        categoryInput.addEventListener(
            'change', updateRegionVisibility
        );

        // 최초 화면 접속 시 실행
        updateRegionVisibility();
    }
}