// 에디터 신규 이미지 파일 관리(임시주소 : 실제파일)
const editorImageFiles = new Map();

// 기존 S3 이미지 메타데이터 관리
const existingEditorImages = new Map();

document.querySelectorAll('#editorExistingImageData span')
    .forEach(function(element) {

        existingEditorImages.set(element.dataset.src, {

            size: Number(element.dataset.size),

            hash: element.dataset.hash

        });

    });

// 이미지 선택 및 검사 진행 여부
let editorImagePicking = false;

// 게시글 중복 제출 방지
let boardSubmitting = false;

// 게시글 본문 에디터
const communityEditor = Jodit.make('#boardContent', {

    language: 'ko',

    height: 400,

    width: '100%',

    placeholder: '게시글 내용을 입력해주세요.',

    toolbarAdaptive: false,

    showCharsCounter: false,

    showWordsCounter: false,

    showXPathInStatusbar: false,

    buttons: [
        'undo', 'redo', '|',
        'font', 'fontsize', 'paragraph', '|',
        'bold', 'italic', 'underline', 'strikethrough', '|',
        'brush', '|',
        'align', 'ul', 'ol', '|',
        'table', 'link',
        {
            name: 'communityImage',
            icon: 'image',
            tooltip: '이미지 삽입',

            exec: function(editor) {

                selectEditorImage(editor);

            }
        },
        '|', 'hr', 'fullsize'
    ],

    enableDragAndDropFileToEditor: false,

    uploader: {
        insertImageAsBase64URI: false
    }

});

// 에디터 HTML에서 실제 텍스트 추출
function getEditorText() {

    const template = document.createElement('template');

    template.innerHTML = communityEditor.value;

    return template.content.textContent;
}

// 에디터 글자 수 실시간 표시
function updateEditorCharCount() {

    const contentInput =
        document.getElementById('boardContent');

    const countText =
        document.getElementById('boardContentCount');

    const countArea =
        countText.closest('.char-count');

    const maxLength =
        Number(contentInput.dataset.maxLength);

    const currentLength =
        getCharLength(getEditorText());

    // 현재 글자 수 표시
    countText.textContent =
        currentLength.toLocaleString();

    // 최대 글자 수 초과 여부
    const isOver = currentLength > maxLength;

    countArea.classList.toggle('is-over', isOver);

    return !isOver;
}

// 에디터 내용 변경 시 실시간 글자 수 표시
communityEditor.events.on('change', function() {

    updateEditorCharCount();

    updateEditorImageInfo();

    updateThumbnailPreview();

});

// 에디터 초기화 완료 후 최초 글자 수 표시
communityEditor.waitForReady().then(function() {

    updateEditorCharCount();

    updateEditorImageInfo();

    updateThumbnailPreview();

});

//에디터 본문 유효성 검사
function validateEditorContent() {

    const contentText = getEditorText();

    // 공백 및 에디터의 데이터 제거
    const emptyCheckText = contentText
        .replace(/[\s\u200B\uFEFF]/g, '');

    // 본문 이미지 존재 여부
    const hasImage =
        communityEditor.editor.querySelector('img') != null;

    // 텍스트와 이미지가 모두 없는 경우
    if (emptyCheckText === '' && !hasImage) {

        return '게시글 내용 또는 이미지를 첨부해주세요.';

    }

    // 본문 글자 수 검사
    if (!updateEditorCharCount()) {

        return '게시글 내용은 20,000자 이하로 입력해주세요.';

    }

    return null;

}

// 에디터 본문 입력 요소
const editorContentInput =
    document.getElementById('boardContent');

editorContentInput.removeAttribute('required');

// 에디터 이미지 및 HTML 서버 전송
editorContentInput.form.addEventListener('submit', function(event) {

    // 기존 유효성 검사에서 제출이 차단된 경우
    if (event.defaultPrevented) {
        return;
    }

    // 제출 중인 경우 추가 요청 차단
    if (boardSubmitting) {

        event.preventDefault();

        return;
    }

    // 이미지 검사 중 제출 방지
    if (editorImagePicking) {

        event.preventDefault();
        alert('이미지 검사 중입니다.');

        return;
    }

    try {
        // 에디터 본문 유효성 검사
        const validationMessage = validateEditorContent();

        if (validationMessage != null) {

            event.preventDefault();

            alert(validationMessage);

            communityEditor.focus();

            return;
        }

        // 제출 직전 전체 이미지 정보 검사
        const state = getEditorImageState();

        if (state.count > MAX_IMAGE_COUNT) {

            event.preventDefault();

            alert('이미지는 최대 10개까지 첨부할 수 있습니다.');

            return;
        }

        if (state.totalSize > MAX_TOTAL_IMAGE_SIZE) {

            event.preventDefault();

            alert('전체 이미지 용량은 40MB 이하로 제한됩니다.');

            return;
        }

        // 동일한 이미지 주소 중복 검사
        const usedSources = new Set();

        for (const img of communityEditor.editor.querySelectorAll('img')) {

            const src = img.getAttribute('src');

            if (usedSources.has(src)) {

                event.preventDefault();

                alert('동일한 이미지는 중복 첨부할 수 없습니다.');

                return;
            }

            usedSources.add(src);
        }
        // 본문 HTML 및 신규 이미지 파일 가져오기
        const payload = buildEditorImagePayload();

        // 실제 이미지 전송 목록 생성
        const dataTransfer = new DataTransfer();

        payload.files.forEach(function(file) {

            dataTransfer.items.add(file);

        });

        // 서버에 전송할 HTML 및 이미지 설정
        editorContentInput.value = payload.html;

        imageInput.files = dataTransfer.files;

        // 검증 및 전송 데이터 설정 완료
        boardSubmitting = true;

    } catch (error) {

        event.preventDefault();

        console.error(error);

        alert('본문 이미지 처리에 실패했습니다.');

    }

});

// 에디터 이미지 선택 및 삽입
function selectEditorImage(editor) {

    if (editorImagePicking) {
        return;
    }

    // 현재 에디터 커서 위치 저장
    editor.s.save();

    const input = document.createElement('input');

    input.type = 'file';
    input.accept = '.jpg,.jpeg,.png,.gif,.webp';
    input.hidden = true;

    document.body.appendChild(input);

    editorImagePicking = true;

    // 이미지 선택
    input.addEventListener('change', async function() {

        try {

            const file = input.files[0];

            if (!file) {
                return;
            }

            // 에디터 이미지 통합 유효성 검사
            const validationMessage = await validateEditorImages(file);

            if (validationMessage != null) {

                alert(validationMessage);

                return;
            }

            // 이미지 임시 주소 생성
            const imageUrl = URL.createObjectURL(file);

            // 실제 이미지 파일 보관
            editorImageFiles.set(imageUrl, file);

            // 기존 커서 위치 복구
            editor.s.restore();

            // 본문에 이미지 삽입
            editor.s.insertImage(imageUrl, null, 300);

        } catch (error) {

            console.error(error);
            alert('이미지 삽입에 실패했습니다.');

        } finally {

            editor.s.restore();

            editorImagePicking = false;

            input.remove();

        }

    });

    // 파일 선택 취소
    input.addEventListener('cancel', function() {

        editor.s.restore();

        editorImagePicking = false;

        input.remove();

    });

    input.click();
}


// 에디터 본문과 실제 이미지 파일 연결
function buildEditorImagePayload() {

    const template = document.createElement('template');

    template.innerHTML = communityEditor.value;

    const files = [];

    const images = template.content.querySelectorAll('img');

    const isUpdate = new URL(editorContentInput.form.action)
        .pathname.endsWith('/community/update');

    for (const img of images) {

        // 이미지 주소 가져오기
        const imageUrl = img.getAttribute('src') || '';

        // 기존 S3 이미지 주소 검사
        const isExistingImage =
            /^\/community\/image\/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\.(jpg|jpeg|png|gif|webp)$/
                .test(imageUrl);

        // 수정 화면의 기존 이미지는 주소 유지
        if (isUpdate && isExistingImage) {
            continue;
        }

        // 신규 이미지의 실제 파일 가져오기
        const file = editorImageFiles.get(imageUrl);

        if (!file) {

            throw new Error('올바르지 않은 이미지 정보입니다.');
        }

        // 신규 이미지 파일 목록에 추가
        const index = files.length;

        files.push(file);

        // 신규 이미지 주소 변환
        img.setAttribute(
            'src',
            '/community/pending-image/' + index
        );
    }

    return {
        html: template.innerHTML,
        files: files
    };
}

// 현재 에디터 본문의 이미지 정보 조회
function getEditorImageState() {

    const images =
        communityEditor.editor.querySelectorAll('img');

    const files = [];

    const existingImages = [];

    let totalSize = 0;

    for (const img of images) {

        const src = img.getAttribute('src');

        // 신규 이미지 확인
        const file = editorImageFiles.get(src);

        if (file) {

            files.push(file);

            totalSize += file.size;

            continue;
        }

        // 기존 이미지 확인
        const existingImage = existingEditorImages.get(src);

        if (!existingImage
            || !Number.isSafeInteger(existingImage.size)
            || existingImage.size <= 0
            || !/^[0-9a-f]{64}$/.test(existingImage.hash)) {

            throw new Error('기존 이미지 정보가 올바르지 않습니다.');
        }

        existingImages.push(existingImage);

        totalSize += existingImage.size;
    }

    return {

        count: images.length,

        totalSize: totalSize,

        files: files,

        existingImages: existingImages

    };
}


// 대표 이미지 미리보기 갱신
function updateThumbnailPreview() {

    const previewList =
        document.getElementById('thumbnailPreviewList');

    const thumbnailIndex =
        document.getElementById('thumbnailIndex');

    const thumbnailSelectGroup =
        document.getElementById('thumbnailSelectGroup');

    // 필요한 요소가 없으면 종료
    if (!previewList || !thumbnailIndex || !thumbnailSelectGroup) {
        return;
    }

    // 현재 선택된 대표 이미지 주소 저장
    const selectedThumbnailSrc =
        thumbnailSelectGroup.dataset.selectedThumbnailSrc || '';

    // 현재 에디터 본문의 이미지 가져오기
    const images =
        Array.from(communityEditor.editor.querySelectorAll('img'));

    // 기존 미리보기 초기화
    previewList.replaceChildren();

    // 이미지가 없는 경우
    if (images.length === 0) {

        const emptyMessage = document.createElement('p');

        emptyMessage.className = 'thumbnail-empty';

        emptyMessage.textContent =
            '본문에 이미지를 첨부하면 여기에 표시됩니다.';

        previewList.appendChild(emptyMessage);

        thumbnailIndex.value = 0;

        // 선택된 이미지 정보 초기화
        delete thumbnailSelectGroup.dataset.selectedThumbnailSrc;

        return;
    }

    // 기존에 선택했던 이미지가 현재 본문에 있는지 확인
    let selectedIndex = images.findIndex(function(img) {

        return img.getAttribute('src') === selectedThumbnailSrc;

    });

    // 기존 선택 이미지가 없다면 첫 번째 이미지 선택
    if (selectedIndex === -1) {

        selectedIndex = 0;

    }

    // 이미지마다 미리보기 생성
    images.forEach(function(img, index) {

        // 미리보기 이미지 생성
        const previewImage = document.createElement('img');

        // 에디터 이미지 주소 사용
        const imageSrc = img.getAttribute('src');

        previewImage.src = imageSrc;

        // 미리보기 CSS 클래스 지정
        previewImage.className = 'thumbnail-preview-image';

        // 현재 대표 이미지에 선택 표시
        if (index === selectedIndex) {

            previewImage.classList.add('selected');

        }

        // 이미지 클릭 시 대표 이미지 선택
        previewImage.addEventListener('click', function() {

            // 모든 이미지의 선택 표시 제거
            previewList.querySelectorAll('img').forEach(function(image) {

                image.classList.remove('selected');

            });

            // 클릭한 이미지에 선택 표시
            previewImage.classList.add('selected');

            // 선택한 이미지 순서 저장
            thumbnailIndex.value = index;

            // 선택한 이미지 주소 저장
            thumbnailSelectGroup.dataset.selectedThumbnailSrc =
                imageSrc;

        });

        // 미리보기 영역에 이미지 추가
        previewList.appendChild(previewImage);

    });

    // 현재 대표 이미지의 순서 저장
    thumbnailIndex.value = selectedIndex;

    // 현재 선택된 이미지 주소 저장
    thumbnailSelectGroup.dataset.selectedThumbnailSrc =
        images[selectedIndex].getAttribute('src');

}


// 에디터 이미지 개수 및 용량 실시간 표시
function updateEditorImageInfo() {

    const countText =
        document.getElementById('imageCountText');

    const sizeText =
        document.getElementById('imageSizeText');

    const countBar =
        document.getElementById('imageCountBar');

    const sizeBar =
        document.getElementById('imageSizeBar');

    try {

        // 현재 에디터 본문의 이미지 정보
        const state = getEditorImageState();

        // 전체 이미지 용량 MB 변환
        const totalSizeMB = state.totalSize / 1024 / 1024;

        // 개수 및 용량 표시
        countText.textContent =
            state.count + ' / 10개';

        sizeText.textContent =
            totalSizeMB.toFixed(2) + ' / 40MB';

        // 진행률 계산
        const countPercent =
            state.count / MAX_IMAGE_COUNT * 100;

        const sizePercent =
            state.totalSize / MAX_TOTAL_IMAGE_SIZE * 100;

        // 진행률 막대 갱신
        countBar.style.width =
            Math.min(countPercent, 100) + '%';

        sizeBar.style.width =
            Math.min(sizePercent, 100) + '%';

    } catch (error) {

        countText.textContent = '확인 필요';
        sizeText.textContent = '확인 필요';

        countBar.style.width = '0%';
        sizeBar.style.width = '0%';

        console.error(error);
    }
}

// 에디터 이미지 통합 유효성 검사
async function validateEditorImages(newFile) {

    // 현재 본문 이미지 정보
    const state = getEditorImageState();

    // 전체 이미지 개수 검사
    if (state.count + 1 > MAX_IMAGE_COUNT) {

        return '이미지는 최대 10개까지 첨부할 수 있습니다.';
    }

    // 빈 파일 검사
    if (newFile.size === 0) {

        return '비어 있는 파일은 첨부할 수 없습니다.';
    }

    // 개별 이미지 용량 검사
    if (newFile.size > MAX_IMAGE_SIZE) {

        return '이미지는 한 장당 5MB 이하로 첨부해주세요.';
    }

    // 기존 + 신규 이미지 전체 용량 검사
    if (state.totalSize + newFile.size > MAX_TOTAL_IMAGE_SIZE) {

        return '전체 이미지 용량은 40MB 이하로 제한됩니다.';
    }

    // 확장자 검사
    const extension = newFile.name.split('.').pop().toLowerCase();

    const expectedMime = ALLOWED_IMAGE_TYPES[extension];

    if (!expectedMime) {

        return '지원하지 않는 이미지 확장자입니다.';
    }

    // MIME Type 검사
    if (newFile.type !== expectedMime) {

        return '이미지 확장자와 파일 형식이 일치하지 않습니다.';
    }

    // 실제 이미지 형식 검사
    if (!await validateImageSignature(newFile)) {

        return '실제 이미지 파일 형식이 올바르지 않습니다.';
    }

    // SHA-256 중복 이미지 검사
    if (window.crypto && window.crypto.subtle) {

        const newHash = await getImageHash(newFile);

        // 기존 S3 이미지와 비교
        for (const image of state.existingImages) {

            if (image.hash === newHash) {

                return '동일한 이미지는 중복 첨부할 수 없습니다.';
            }
        }

        // 이미 삽입한 신규 이미지와 비교
        for (const file of state.files) {

            const hash = await getImageHash(file);

            if (hash === newHash) {

                return '동일한 이미지는 중복 첨부할 수 없습니다.';
            }
        }
    }

    return null;
}

// 브라우저 뒤로가기 시 제출 상태 초기화
window.addEventListener('pageshow', function() {

    boardSubmitting = false;

});
