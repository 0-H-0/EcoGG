let comicTimers = [];

// 애니메이션 재생 상태에 따른 화면 구성
const updateComicControls = (isCompleted) => {
    document.getElementById('showAllComicBtn').hidden = isCompleted;
    document.getElementById('replayComicBtn').hidden = !isCompleted;
	document.querySelector('.grade-guide .grade-guide-header').hidden = !isCompleted;
	document.querySelector('.grade-guide .grade-guide-table').hidden = !isCompleted;
};

// 만화 재생 초기화
const resetComic = () => {
	document.querySelector('.grade-guide .comic-viewport').classList.remove('ready', 'completed');
    // 기존 애니메이션 타이머 제거
    comicTimers.forEach(timer => clearTimeout(timer));
    comicTimers = [];

    // 만화 완성 상태 초기화
    document.querySelector('.grade-guide .comic-container').classList.remove('completed');

    // 개별 장면 상태 초기화
    document.querySelectorAll('.grade-guide .comic-cut').forEach(cut => {
        cut.classList.remove('visible', 'previous');
    });

    // 제어 버튼 초기화
    updateComicControls(false);
};

// 선택한 만화 장면으로 카메라 이동
const moveComicCamera = (cut) => {
    const viewport = document.querySelector('.grade-guide .comic-viewport');
    const container = document.querySelector('.grade-guide .comic-container');

    // 선택한 장면이 화면에 들어오도록 확대 비율 계산
    const scale = Math.min(viewport.clientWidth / cut.offsetWidth, viewport.clientHeight / cut.offsetHeight);

    // 선택한 장면이 화면 중앙에 위치하도록 이동 거리 계산
    const x = (viewport.clientWidth - cut.offsetWidth * scale) / 2 - cut.offsetLeft * scale;
    const y = (viewport.clientHeight - cut.offsetHeight * scale) / 2 - cut.offsetTop * scale;

    // 카메라 이동 및 확대
    container.style.transform = `translate(${x}px, ${y}px) scale(${scale})`;
};

// 만화 애니메이션 재생
const playComic = () => {
    resetComic();

    const viewport = document.querySelector('.grade-guide .comic-viewport');
    const container = document.querySelector('.grade-guide .comic-container');
    const cuts = document.querySelectorAll('.grade-guide .comic-cut');

    viewport.classList.remove('completed');
	
	// 첫 번째 장면을 전환 효과 없이 미리 배치
	container.style.transition = 'none';
	moveComicCamera(cuts[0]);
	container.getBoundingClientRect();
	container.style.transition = '';

	// 첫 번째 장면 준비 완료
	viewport.classList.add('ready');

    cuts.forEach((cut, index) => {
        comicTimers.push(setTimeout(() => {
            moveComicCamera(cut);
        }, index * 3000));
    });

    // 재생 완료 후 전체 만화 공개
    comicTimers.push(setTimeout(() => {
        container.style.transform = 'none';
        viewport.classList.add('completed');
        updateComicControls(true);
    }, cuts.length * 3000));
};

// 애니메이션 건너뛰기
const showAllComic = () => {
    resetComic();

    const viewport = document.querySelector('.grade-guide .comic-viewport');
    const container = document.querySelector('.grade-guide .comic-container');

    // 카메라 확대 및 이동 초기화
    container.style.transition = 'none';
    container.style.transform = 'none';

    // 완성된 만화 표시
    viewport.classList.add('ready', 'completed');
    container.getBoundingClientRect();
    container.style.transition = '';

    updateComicControls(true);
};
// 애니메이션 제어 버튼 이벤트
document.getElementById('showAllComicBtn')?.addEventListener('click', showAllComic);
document.getElementById('replayComicBtn')?.addEventListener('click', playComic);