// 이미지 서버 전송용 요소
const imageInput = document.getElementById('images');

// 이미지 첨부 제한
const MAX_IMAGE_COUNT = 10;
const MAX_IMAGE_SIZE = 5 * 1024 * 1024;
const MAX_TOTAL_IMAGE_SIZE = 40 * 1024 * 1024;

// 이미지 파일별 SHA-256 해시값 캐시
const imageHashCache = new WeakMap();

// 허용 이미지 확장자 및 MIME Type
const ALLOWED_IMAGE_TYPES = {
    jpg: 'image/jpeg',
    jpeg: 'image/jpeg',
    png: 'image/png',
    gif: 'image/gif',
    webp: 'image/webp'
};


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

    for (let i = 0;i < signature.length;i++) {

        if (header[offset + i] !== signature[i]) {
            return false;
        }
    }

    return true;
}


// 이미지 SHA-256 해시값 생성 및 재사용
async function getImageHash(file) {

    // 이미 계산한 해시값이 있으면 반환
    if (imageHashCache.has(file)) {

        return imageHashCache.get(file);
    }

    // 이미지 파일 데이터 읽기
    const buffer = await file.arrayBuffer();

    // SHA-256 해시값 계산
    const hashBuffer = await crypto.subtle.digest(
        'SHA-256', buffer
    );

    const hashArray = Array.from(
        new Uint8Array(hashBuffer)
    );

    // 해시값 문자열 변환
    const hash = hashArray.map(function(byte) {

        return byte.toString(16).padStart(2, '0');

    }).join('');

    // 계산된 해시값 저장
    imageHashCache.set(file, hash);

    return hash;
}