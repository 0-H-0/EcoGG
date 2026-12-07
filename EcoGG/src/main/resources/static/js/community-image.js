// 이미지 첨부 관련 요소
const imageInput = document.getElementById('images');
const imagePreview = document.getElementById('imagePreview');
const fileText = document.querySelector('.file-upload-text strong');

// 신규 첨부 이미지 목록
let selectedFiles = [];

// 이미지 첨부 제한
const MAX_IMAGE_COUNT = 10;
const MAX_IMAGE_SIZE = 5 * 1024 * 1024;
const MAX_TOTAL_IMAGE_SIZE = 40 * 1024 * 1024;

// 허용 이미지 확장자 및 MIME Type
const ALLOWED_IMAGE_TYPES = {
	jpg: 'image/jpeg',
	jpeg: 'image/jpeg',
	png: 'image/png',
	gif: 'image/gif',
	webp: 'image/webp'
};



// 이미지 선택 시 실행
if (imageInput && imagePreview && fileText) {
	
	// 이미지 개수 및 용량
	updateImageInfo();

	imageInput.addEventListener('change', async function () {

	    const incomingFiles = Array.from(imageInput.files);

	    const newFiles = [
	        ...selectedFiles,
	        ...incomingFiles
	    ];

	    // 개수, 용량, 확장자, MIME Type 검사
	    const validationMessage = validateImageFiles(newFiles);

	    if (validationMessage != null) {

	        updateImageFiles();
	        alert(validationMessage);

	        return;
	    }

	    // 검사 중 기존 첨부 목록 유지
	    updateImageFiles();

	    // 검사 중 추가 파일 선택 방지
	    imageInput.disabled = true;

	    try {

	        // 새로 선택한 이미지의 실제 파일 형식 검사
	        for (const file of incomingFiles) {

	            const valid = await validateImageSignature(file);

	            if (!valid) {

	                alert('실제 이미지 파일 형식이 올바르지 않습니다.');

	                return;
	            }
	        }
			
			// 이미지별 해시값 저장
			const imageHashes = new Map();

			if (window.crypto && window.crypto.subtle) {

			    for (const file of newFiles) {

			        const hash = await getImageHash(file);

			        imageHashes.set(file, hash);

			    }
			}
			
			
	        // 검사 중 변경된 첨부 상태까지 반영
	        const finalFiles = [
	            ...selectedFiles,
	            ...incomingFiles
	        ];

	        const finalMessage = validateImageFiles(finalFiles);

	        if (finalMessage != null) {
	            alert(finalMessage);
	            return;
	        }
			
			// 중복 이미지 검사
			if (window.crypto && window.crypto.subtle) {

			    const uniqueHashes = new Set();

			    for (const file of finalFiles) {

			        const hash = imageHashes.get(file);

			        if (uniqueHashes.has(hash)) {

			            alert('동일한 이미지는 중복 첨부할 수 없습니다.');

			            return;
			        }

			        uniqueHashes.add(hash);

			    }
			}

	        // 모든 검증 성공 시 첨부
	        selectedFiles = finalFiles;

	        renderImagePreview();

		} catch (error) {

		    console.error('이미지 검증 오류:', error);

		    alert('이미지 파일을 읽을 수 없습니다.');

	    } finally {
			
			

	        imageInput.disabled = false;

	        updateImageFiles();

	    }

	});

// 게시글 등록전 이미지 최종 검사
imageInput.form.addEventListener('submit', function (event) {

	// 이미지 검사 중 게시글 제출 방지
    if (imageInput.disabled) {

        event.preventDefault();

        alert('이미지 검사 중입니다.');
		
		return;

    }
	
	// 최종 이미지 유효성 검사
	const validationMessage = validateImageFiles(selectedFiles);
	
	if(validationMessage != null) {
		
		event.preventDefault();
		
		alert(validationMessage);
		
		return;
	}
	
	// 실제 첨부 파일 목록 최종 갱신
	
	updateImageFiles();

});

}

// 기존 이미지 개수(삭제 예정 이미지 제외)
function getExistingImageCount() {
	
	return imageInput.form.querySelectorAll(
		'.existing-preview-item input[name="deleteImageNo"]:not(:checked)'
	).length;
}

// 신규 첨부 이미지 전체 용량
function getTotalImageSize(files) {
	
	let totalSize = 0;
	
	files.forEach(function(file) {
		
		totalSize += file.size;
		
	});
	
	return totalSize;
}

function updateImageInfo() {
	
	const totalCount = 
		getExistingImageCount() + selectedFiles.length;
		
	const totalSize = getTotalImageSize(selectedFiles);
	
	const totalSizeMB = totalSize / 1024 / 1024;
	
	// 개수 및 용량 표시
	document.getElementById('imageCountText').textContent = 
		totalCount + ' / 10개';
		
	document.getElementById('imageSizeText').textContent =
		totalSizeMB.toFixed(2) + ' / 40MB';
	
	// 진행률 계산
	const countPercent =
		totalCount / MAX_IMAGE_COUNT * 100;
		
	const sizePercent =
		totalSize / MAX_TOTAL_IMAGE_SIZE * 100;
		
	// 진행률 표시
	document.getElementById('imageCountBar').style.width =
		Math.min(countPercent, 100) + '%';
		
	document.getElementById('imageSizeBar').style.width =
		Math.min(sizePercent, 100) + '%';
		
}


// 신규 첨부 이미지 유효성 검사
function validateImageFiles(files) {

    // 기존 이미지와 신규 이미지 개수 합산
    const totalCount = getExistingImageCount() + files.length;

    // 전체 이미지 개수 검사
    if (totalCount > MAX_IMAGE_COUNT) {

        return '이미지는 최대 10개까지 첨부할 수 있습니다.';

    }

    for (const file of files) {

        // 빈 파일 검사
        if (file.size === 0) {

            return '비어 있는 파일은 첨부할 수 없습니다.';

        }

        // 개별 이미지 용량 검사
        if (file.size > MAX_IMAGE_SIZE) {

            return '이미지는 한 장당 5MB 이하로 첨부해주세요.';
		
        }
		
		const extension = file.name.split('.').pop().toLowerCase();
		
		// 확장자에 해당하는 MIME Type 조회
		const expectedMime = ALLOWED_IMAGE_TYPES[extension];
		
		if(!expectedMime) {
			
			return '지원하지 않는 이미지 확장자입니다.';
				
		 }
		 
		 // MIME Type 검사
		 if(file.type !== expectedMime) {
			
			return '이미지 확장자와 파일 형식이 일치하지 않습니다.';
			
		 }
    }

    // 신규 이미지 전체 용량 검사
    if (getTotalImageSize(files) > MAX_TOTAL_IMAGE_SIZE) {

        return '첨부 이미지의 전체 용량은 40MB 이하로 제한됩니다.';

    }

    return null;
}

// 실제 이미지 파일 시그니처 검사
async function validateImageSignature(file) {

    const buffer = await file.slice(0, 16).arrayBuffer();

    const header = new Uint8Array(buffer);

    if (header.length < 16) {
        return false;
    }

    switch (file.type) {

        case 'image/jpeg':
            return matchesImageHeader(
                header, 0, 0xFF, 0xD8, 0xFF
            );

        case 'image/png':
            return matchesImageHeader(
                header, 0,
                0x89, 0x50, 0x4E, 0x47,
                0x0D, 0x0A, 0x1A, 0x0A
            );

        case 'image/gif':
            return matchesImageHeader(
                header, 0,
                0x47, 0x49, 0x46, 0x38, 0x37, 0x61
            ) || matchesImageHeader(
                header, 0,
                0x47, 0x49, 0x46, 0x38, 0x39, 0x61
            );

        case 'image/webp':
            return matchesImageHeader(
                header, 0, 0x52, 0x49, 0x46, 0x46
            ) && matchesImageHeader(
                header, 8, 0x57, 0x45, 0x42, 0x50
            );

        default:
            return false;
    }
}

// 이미지 시그니처 비교
function matchesImageHeader(header, offset, ...signature) {

    if (header.length < offset + signature.length) {
        return false;
    }

    for (let i = 0; i < signature.length; i++) {

        if (header[offset + i] !== signature[i]) {
            return false;
        }

    }

    return true;
}

// 이미지 SHA-256 해시값 생성
async function getImageHash(file) {

    const buffer = await file.arrayBuffer();

    const hashBuffer = await crypto.subtle.digest(
        'SHA-256', buffer
    );

    const hashArray = Array.from(new Uint8Array(hashBuffer));

    return hashArray.map(function (byte) {
        return byte.toString(16).padStart(2, '0');
    }).join('');
}


// 실제 첨부 파일 목록 갱신
function updateImageFiles() {

    const dataTransfer = new DataTransfer();

    selectedFiles.forEach(function (file) {
        dataTransfer.items.add(file);
    });

    imageInput.files = dataTransfer.files;

    // 선택한 이미지 개수 표시
    if (selectedFiles.length > 0) {

        fileText.textContent =
            selectedFiles.length + '개의 이미지가 선택되었습니다.';

    } else {

        fileText.textContent = '이미지를 첨부해 주세요';

    }
	
	updateImageInfo();
	
}


// 신규 이미지 미리보기
function renderImagePreview() {

    imagePreview.replaceChildren();

    selectedFiles.forEach(function (file, index) {

        // 이미지 미리보기 영역 생성
        const previewItem = document.createElement('div');

        previewItem.className = 'preview-item';

        // 미리보기 이미지 생성
        const img = document.createElement('img');

        const imageUrl = URL.createObjectURL(file);

        img.alt = file.name;

        // 이미지 로딩 후 임시 URL 해제
        img.onload = function () {
            URL.revokeObjectURL(imageUrl);
        };

        img.onerror = function () {
            URL.revokeObjectURL(imageUrl);
        };

        img.src = imageUrl;

        // 신규 이미지 첨부 취소 버튼
        const removeButton = document.createElement('button');

        removeButton.type = 'button';
        removeButton.className = 'preview-remove';
        removeButton.textContent = '×';

        removeButton.setAttribute('aria-label', '이미지 첨부 취소');

        // 첨부 취소 버튼 클릭
        removeButton.addEventListener('click', function () {

            selectedFiles.splice(index, 1);

            updateImageFiles();
            renderImagePreview();

        });

        previewItem.appendChild(img);
        previewItem.appendChild(removeButton);

        imagePreview.appendChild(previewItem);

    });

}


// 기존 첨부 이미지 삭제 및 삭제 취소
function toggleExistingImage(button) {

    const previewItem =
        button.closest('.existing-preview-item');

    const checkbox =
        previewItem.querySelector('input[name="deleteImageNo"]');

    const deleteStatus =
        previewItem.querySelector('.delete-status');
	
	// 기존 이미지 삭제 취소 시 최대 개수 검사
	if(checkbox.checked) {
		
		const totalCount = getExistingImageCount() + selectedFiles.length + 1;
		
		if(totalCount > MAX_IMAGE_COUNT) {
			
			alert('이미지는 최대 10개까지 첨부할 수 있습니다.');
			
			return;
		}
	}
		
		
    // 삭제 여부 변경
    checkbox.checked = !checkbox.checked;

    previewItem.classList.toggle(
        'is-deleted', checkbox.checked
    );

    deleteStatus.hidden = !checkbox.checked;

    if (checkbox.checked) {

        button.textContent = '↶';
        button.title = '삭제 취소';
        button.setAttribute('aria-label', '이미지 삭제 취소');

    } else {

        button.textContent = '×';
        button.title = '이미지 삭제';
        button.setAttribute('aria-label', '기존 이미지 삭제');

    }
	
	updateImageInfo();
	
}

