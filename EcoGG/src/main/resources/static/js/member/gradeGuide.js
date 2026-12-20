let comicTimers = [];

// 애니메이션 재생 상태에 따른 버튼 표시
const updateComicControls = (isCompleted) => {
    document.querySelector('.grade-guide-skip').hidden = isCompleted;
    document.querySelector('.grade-guide-controls').hidden = !isCompleted;
};

// 애니메이션 초기화
const resetComic = () => {
    // 기존 애니메이션 타이머 제거
    comicTimers.forEach(timer => clearTimeout(timer));
    comicTimers = [];

    // 개별 장면 초기화
    document.querySelectorAll('.grade-guide .comic-cut').forEach(cut => {
        cut.classList.remove('visible');
    });

    // 제어 버튼 초기화
    updateComicControls(false);
};

// 만화 애니메이션 재생
const playComic = () => {
    resetComic();

    const cuts = document.querySelectorAll('.grade-guide .comic-cut');
    const interval = 1350;

    // 각 장면을 순서대로 표시
    cuts.forEach((cut, index) => {
        comicTimers.push(setTimeout(() => {
            cut.classList.add('visible');
        }, index * interval));
    });

    // 재생 완료 후 하단 버튼 표시
    comicTimers.push(setTimeout(() => {
        updateComicControls(true);
    }, cuts.length * interval));
};

// 애니메이션 건너뛰기
const showAllComic = () => {
    resetComic();

    // 모든 장면 표시
    document.querySelectorAll('.grade-guide .comic-cut').forEach(cut => {
        cut.classList.add('visible');
    });

    updateComicControls(true);
};

// 회원가입 화면으로 전환
const startEnroll = () => {
    resetComic();

    document.querySelector('.grade-guide').hidden = true;
    document.body.classList.remove('intro-active');
};

// 애니메이션 제어 버튼 이벤트
document.getElementById('showAllComicBtn').addEventListener('click', showAllComic);
document.getElementById('replayComicBtn').addEventListener('click', playComic);
document.getElementById('startEnrollBtn').addEventListener('click', startEnroll);

// 페이지 진입 시 애니메이션 자동 재생
playComic();