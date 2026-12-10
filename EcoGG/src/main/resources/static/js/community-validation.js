// 문자열 글자 수 계산
function getCharLength(value) {
    return Array.from(value).length;
}

// 입력창 글자 수 표시 및 초과 여부 검사
function updateCharCount(input) {

    const maxLength = Number(input.dataset.maxLength);
    const currentLength = getCharLength(input.value);

    const countArea = input.nextElementSibling;
    const countText = countArea.querySelector('span');

    countText.textContent = currentLength.toLocaleString();

    const isOver = currentLength > maxLength;

    input.classList.toggle('is-over', isOver);
    countArea.classList.toggle('is-over', isOver);

    return !isOver;
}


// 게시글 입력창 가져오기
const boardTitleInput = document.getElementById('boardTitle');
const boardContentInput = document.getElementById('boardContent');


// 게시글 등록 및 수정 페이지
if (boardTitleInput && boardContentInput) {

    const boardForm = boardTitleInput.form;

    const inputs = boardContentInput.dataset.richEditor === 'true'
        ? [boardTitleInput]
        : [boardTitleInput, boardContentInput];

    inputs.forEach(function(input) {

        updateCharCount(input);

        input.addEventListener('input', function() {

            updateCharCount(input);

        });

    });


    // 게시글 등록 및 수정 전 유효성 검사
    boardForm.addEventListener('submit', function(event) {

        for (const input of inputs) {

            const fieldName =
                input.id === 'boardTitle' ? '제목' : '내용';

            const maxLength = Number(input.dataset.maxLength);

            if (input.value.trim() === '') {

                event.preventDefault();

                alert('게시글 ' + fieldName + '을 입력해주세요.');

                input.focus();

                return;
            }

            // 글자 수 검사
            if (!updateCharCount(input)) {

                event.preventDefault();

                alert(
                    '게시글 ' + fieldName + '은 '
                    + maxLength.toLocaleString()
                    + '자 이하로 입력해주세요.'
                );

                input.focus();

                return;
            }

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