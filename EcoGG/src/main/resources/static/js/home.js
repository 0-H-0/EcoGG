// ==============================
// 데이터 및 공통 변수
// ==============================

const categories = ['에너지', '자동차', '실천활동']; // 실천활동 분야
const categoryColors = ['#1261bd', '#e99b32', '#459b77']; // 분야별 색상

// 전체 실천 현황
const homeData = {
    totalMembers: 1250,
    totalPoints: 285600,

    // 분야별 누적 예상 탄소 감축량
    carbon: [62.40, 69.30, 28.80],
    iotEvents: 0,
    latestCarbon: 0,
    // 분야별 누적 실천 건수
    practices: [3789, 1684, 2947],
    // 지난달 분야별 실천 건수
    lastMonth: [620, 280, 490],
    // 이번 달 분야별 실천 건수
    thisMonth: [780, 350, 610]
};

// ==============================
// 라즈베리파이 시연 데이터
// ==============================

const liveCategories = [
	{
		name: '에너지',
		code: 'ENERGY',
		color: '#1768c2',
		amount: 0.48
	},
	{
		name: '자동차',
		code: 'CAR',
		color: '#e5a044',
		amount: 0.63
	},
	{
		name: '실천활동',
		code: 'ACTION',
		color: '#319b7b',
		amount: 0.24
	}	
];

// 초기 시연 데이터
const liveData = {
	carbon: [62.40, 69.30, 28.80],
	practices: [130, 110, 120],
	recentCarbon: 0,
	receivedCount: 0
};

// 실시간 그래프 관리 변수
const liveInterval = 5000;
const liveMaxPoints = 20;

let liveTimer = null;
	



// 차트 관리 변수
let impactChart = null;
let participationChart = null;

// 커뮤니티 관리 변수
let currentPost = 0;
let postTimer = null;
let isPostPaused = false;
let isPostChanging = false;

// 자동 전환 시간
const postInterval = 5000;

// 숫자에 천 단위 구분 기호 적용
const formatNumber = (number) => number.toLocaleString('ko-KR');
const formatCarbon = value => value.toLocaleString('ko-KR', {
    minimumFractionDigits: 2, maximumFractionDigits: 2
});
const demoBase = [...homeData.carbon];
const demoCounts = [130, 110, 120];
const iotCategories = ['ENERGY', 'CAR', 'ACTION'];
let iotStatus = '연결 중';

// 배열의 전체 합계
const getTotal = (values) => values.reduce((total, value) => total + value, 0);


// ==============================
// 메인 차트
// ==============================

// 그래프 끝점과 수치 연결선 생성
const drawChartConnectors = (chart) => {

    const area = document.querySelector('.premium-chart-area');
    const ns = 'http://www.w3.org/2000/svg';

    let svg = area.querySelector('.premium-chart-connectors');

    // SVG 최초 생성
    if (!svg) {
        svg = document.createElementNS(ns, 'svg');
        svg.classList.add('premium-chart-connectors');
        svg.setAttribute('aria-hidden', 'true');
        area.appendChild(svg);
    }

    const areaRect = area.getBoundingClientRect();
    const canvasRect = chart.canvas.getBoundingClientRect();

    svg.setAttribute(
        'viewBox',
        `0 0 ${areaRect.width} ${areaRect.height}`
    );

    svg.replaceChildren();

    const ids = [
        'liveEnergy',
        'liveCar',
        'livePractice'
    ];

    ids.forEach((id, index) => {

        const meta = chart.getDatasetMeta(index);
        const point = meta.data[meta.data.length - 1];

        if (!point) return;

        const label = document.getElementById(id)
            .closest('.premium-chart-value');

        const labelRect = label.getBoundingClientRect();

        // 연결선 시작 좌표
        const x1 = canvasRect.left - areaRect.left + point.x + 5;
        const y1 = canvasRect.top - areaRect.top + point.y;

        // 연결선 종료 좌표
        const x2 = labelRect.left - areaRect.left;
        const y2 = labelRect.top - areaRect.top
            + labelRect.height / 2;

        const middleX = (x1 + x2) / 2;

        const path = document.createElementNS(ns, 'path');

        path.setAttribute(
            'd',
            `M ${x1} ${y1} L ${middleX} ${y1} L ${x2} ${y2}`
        );

        path.setAttribute('fill', 'none');
        path.setAttribute('stroke', liveCategories[index].color);
        path.setAttribute('stroke-width', '1.2');
        path.setAttribute('opacity', '0.8');

        svg.appendChild(path);
    });
};

// 그래프 끝점에 따른 수치 위치 갱신
const updateChartValuePositions = (chart) => {

    const container = document.querySelector(
        '.premium-chart-values'
    );

    const ids = [
        'liveEnergy',
        'liveCar',
        'livePractice'
    ];

    const height = container.clientHeight;

    // 수치 사이 최소 간격
    const minGap = 48;

    const positions = ids.map((id, index) => {

        const meta = chart.getDatasetMeta(index);
        const point = meta.data[meta.data.length - 1];

        return {
            element: document.getElementById(id)
                .closest('.premium-chart-value'),

            y: point ? point.y : height / 2
        };
    });

    // 위에서 아래 순서로 정렬
    positions.sort((a, b) => a.y - b.y);

    // 수치가 겹치지 않도록 간격 확보
    positions.forEach((item, index) => {

        item.y = Math.max(24, item.y);

        if (index > 0) {
            item.y = Math.max(
                item.y,
                positions[index - 1].y + minGap
            );
        }
    });

    // 그래프 하단 영역을 벗어나지 않도록 조정
    for (let i = positions.length - 1; i >= 0; i--) {

        const maxY = i === positions.length - 1
            ? height - 24
            : positions[i + 1].y - minGap;

        positions[i].y = Math.min(positions[i].y, maxY);
    }

    // 실제 화면 위치 변경
    positions.forEach(item => {
        item.element.style.top = item.y + 'px';
    });
	
	// 그래프 끝점 연결선 갱신
	drawChartConnectors(chart);
};

// 실시간 탄소 감축량 차트 생성
const createCarbonChart = () => {
<<<<<<< HEAD
	const options = getChartOptions('kg CO₂e');
    options.plugins.tooltip.callbacks.label = ({ dataIndex, parsed }) => {
        const share = parsed.y / getTotal(homeData.carbon) * 100;
        return formatCarbon(parsed.y) + ' kg CO₂e · 기여도 ' + share.toFixed(1) + '%';
    };
	options.scales.x.offset = true;
=======
	
	const canvas = document.getElementById('impactChart');
	
	return new Chart(canvas, {
		
		type: 'line',
		
		data: {
			labels: [
				new Date().toLocaleTimeString('ko-KR')
			],
			
			datasets: liveCategories.map((category, index) => ({
				
				label: category.name,
				data: [liveData.carbon[index]],
				
				borderColor: category.color,
				backgroundColor: category.color,
				
				fill:false,
				tension: 0.35,
				borderWidth: 2.5,
				
				pointRadius: (context) => {
					return context.dataIndex === context.dataset.data.length -1 ? 5 : 0;
				},
				
				pointHoverRadius: 6,
				pointBackgroundColor: '#ffffff',
				pointBorderColor: category.color,
				pointBorderWidth: 2
			}))
		},
		
		options: {
			
			responsive: true,
			maintainAspectRatio: false,
			
			animation: {
			    duration: reduceMotion ? 0 : 700,
>>>>>>> 9736320f79b29053ebf6fec12eb1682f897ec232

			    onProgress: (context) => {
			        updateChartValuePositions(context.chart);
			    },

			    onComplete: (context) => {
			        updateChartValuePositions(context.chart);
			    }
			},
			
			interaction: {
				mode: 'index',
				intersect: false
			},
			
			plugins: {
				
				legend: {
					display: false
				},
				
				tooltip: {
					callbacks: {
						label: (context) => {
							return context.dataset.label + ': '
							+ context.parsed.y.toFixed(2) + ' kg CO₂e';
							
						}
					}
				}
			},
			
			scales: {
				
				x: {
					display: false
				},
				
				y: {
					beginAtZero: true,
					grace: '15%',
					
					border: {
						display: false,
						dash: [4, 4]
					},
					
					grid: {
						color: '#e2e8f0',
						drawTicks: false
					},
					
					ticks: {
						color: '#8293a8',
						padding: 10,
						maxTicksLimit: 6
					}
				}
			}
		}
	});
};

// ==============================
// 실시간 시연 데이터 생성 및 갱신
// ==============================

<<<<<<< HEAD
// 차트 제목, 설명 및 범례 변경
const updateChartInfo = () => {
    document.getElementById('iotStatus').textContent = currentChart === 0 ? iotStatus : '월별 비교';
    const title = document.getElementById('chartTitle');
    const sub = document.getElementById('chartSub');
    const legend = document.getElementById('chartLegend');
    const canvas = document.getElementById('impactChart');

    const messageLabel = document.querySelector('.impact-message small');
    const messageText = document.querySelector('.impact-message strong');

    if (currentChart === 0) {
        title.textContent = '분야별 예상 탄소 감축량';
        sub.textContent = 'IoT 시연 · ' + formatNumber(getTotal(demoCounts) + homeData.iotEvents)
            + '건 · 최근 감축량 ' + formatCarbon(homeData.latestCarbon) + ' kg CO₂e';
        messageLabel.textContent = 'OUR LITTLE ACTIONS';
        messageText.innerHTML = '작은 실천이 모여<br>더 큰 변화를 만들어요.';
        canvas.setAttribute('aria-label', '분야별 예상 탄소 감축량 그래프');
        legend.innerHTML = `
            <span class="chart-legend-item">
                <i class="chart-legend-dot" style="background: #1261bd"></i>
                예상 탄소 감축량
            </span>
        `;
    } else {
        title.textContent = '분야별 실천활동 추이';
        sub.textContent = '지난달과 이번 달의 실천 건수 비교';
        messageLabel.textContent = 'GROWING TOGETHER';
        messageText.innerHTML = '함께하는 실천이<br>하루하루 늘어나고 있어요.';
        canvas.setAttribute('aria-label', '월별 분야별 실천 건수 비교 그래프');
        legend.innerHTML = `
            <span class="chart-legend-item">
                <i class="chart-legend-dot" style="background: #1261bd"></i>
                에너지
            </span>
            <span class="chart-legend-item">
                <i class="chart-legend-dot" style="background: #e99b32"></i>
                자동차
            </span>
            <span class="chart-legend-item">
                <i class="chart-legend-dot" style="background: #459b77"></i>
                실천활동
            </span>
        `;
    }
=======
// 랜덤 실천활동 데이터 생성
const generateLiveData = () => {
	
	const index = Math.floor(
		Math.random() * liveCategories.length
	);
	
	const amount = liveCategories[index].amount;
	
	// 분야별 탄소 감축량 증가
	liveData.carbon[index] = Number(
		(liveData.carbon[index] + amount).toFixed(2)
	);
	
	// 실천 건수 증가
	liveData.practices[index]++;
	liveData.receivedCount++;
	
	// 최근 감축량 저장
	liveData.recentCarbon = amount;
	
	// 그래프 갱신
	updateLiveChart();
	
	// 실시간 감축량 및 기여도 갱신
	updateLiveMetrics();
	
	// 전체 실천 현황 갱신
	updateMetrics();
	
>>>>>>> 9736320f79b29053ebf6fec12eb1682f897ec232
};

// 실시간 그래프 갱신
const updateLiveChart = () => {
	
	if(impactChart === null) return;
	
	const chartData = impactChart.data;
	
	// 현재 시간 추가
	chartData.labels.push(
		new Date().toLocaleTimeString('ko-KR')
	);
	
	// 분야별 누적 감축량 추가
	chartData.datasets.forEach((dataset, index) => {
		dataset.data.push(liveData.carbon[index]);
	});
	
	// 최대 20개 데이터 유지
	if(chartData.labels.length > liveMaxPoints) {
		
		chartData.labels.shift();
		
		chartData.datasets.forEach(dataset => {
			dataset.data.shift();
		});
	}
	
	impactChart.update();
	
};

// 5초 간격 자동 갱신
const startLiveTimer = () => {
	
	clearInterval(liveTimer);
	
	liveTimer = setInterval(() => {
		generateLiveData();
	}, liveInterval);
};

// ==============================
// 실시간 감축량 및 기여도 갱신
// ==============================
const updateLiveMetrics = () => {

    // 전체 탄소 감축량 계산
    const totalCarbon = getTotal(liveData.carbon);

    // 누적 예상 탄소 감축량
    document.getElementById('liveTotalCarbon').textContent =
        totalCarbon.toFixed(2);

    // 최근 감축량
    document.getElementById('recentCarbon').textContent =
        '+' + liveData.recentCarbon.toFixed(2) + ' kg';

    // 분야별 감축량 ID
    const carbonIds = [
        'liveEnergy',
        'liveCar',
        'livePractice'
    ];

    // 분야별 기여도 ID
    const contributionIds = [
        'energyContribution',
        'carContribution',
        'practiceContribution'
    ];

    // 분야별 기여도 막대 ID
    const barIds = [
        'energyBar',
        'carBar',
        'practiceBar'
    ];

    liveData.carbon.forEach((value, index) => {

        // 분야별 감축량 표시
        document.getElementById(carbonIds[index]).textContent =
            value.toFixed(2);

        // 기여도 계산
        const ratio = totalCarbon === 0
            ? 0
            : (value / totalCarbon) * 100;

        // 기여도 수치 표시
        document.getElementById(contributionIds[index]).textContent =
            ratio.toFixed(1) + '%';

        // 기여도 막대 너비 변경
        document.getElementById(barIds[index]).style.width =
            ratio + '%';
    });
};

// ==============================
// 전체 실천 현황
// ==============================
const updateMetrics = () => {
<<<<<<< HEAD
    const totalPractices = getTotal(homeData.practices) + homeData.iotEvents;
    const totalCarbon = getTotal(homeData.carbon);

=======
	
	// 기존 실천 건수 + 실시간 수신 건수
    const totalPractices = getTotal(homeData.practices) + liveData.receivedCount;
	
	// 실시간 누적 탄소 감축량
    const totalCarbon = getTotal(liveData.carbon);
	
	// 참여 회원 수
>>>>>>> 9736320f79b29053ebf6fec12eb1682f897ec232
    document.getElementById('totalMembers').textContent =
        formatNumber(homeData.totalMembers);
		
	// 누적 실천 건수
    document.getElementById('totalPractices').textContent =
        formatNumber(totalPractices);
		
	// 누적 탄소 감축량
    document.getElementById('totalCarbon').textContent =
<<<<<<< HEAD
        formatCarbon(totalCarbon);

    document.getElementById('totalPoints').textContent =
        formatNumber(homeData.totalPoints);
=======
        totalCarbon.toFixed(2);
>>>>>>> 9736320f79b29053ebf6fec12eb1682f897ec232
};


// ==============================
// 분야별 참여 비율
// ==============================

// 반원형 도넛 차트 생성
const createParticipationChart = () => {
    const canvas = document.getElementById('participationChart');
    participationChart = new Chart(canvas, {

		        type: 'doughnut',

        data: {
            labels: categories,

            datasets: [{
                data: [...homeData.practices],
                backgroundColor: categoryColors,
                borderWidth: 0,
                hoverOffset: 3
            }]
        },

        options: {
            responsive: true,
            maintainAspectRatio: false,

            // 반원형 차트
            rotation: -90,
            circumference: 180,

            // 도넛 내부 빈 공간
            cutout: '72%',

            animation: {
                duration: 700
            },

            plugins: {
                legend: {
                    display: false
                },

                tooltip: {
                    callbacks: {
                        label: (context) => {

                            const total = getTotal(homeData.practices);

                            const ratio = total === 0
                                ? 0
                                : Math.round(context.raw / total * 100);

                            return context.label + ': '
                                + formatNumber(context.raw)
                                + '건 (' + ratio + '%)';
                        }
                    }
                }
            }
        }
    });
};


// 참여 비율 및 중앙 수치 변경
const updateParticipation = () => {
    const total = getTotal(homeData.practices);
    const ratioIds = [
        'energyRatio',
        'carRatio',
        'practiceRatio'
    ];
    document.getElementById('donutTotal').textContent = formatNumber(total);
    homeData.practices.forEach((value, index) => {
        const ratio = total === 0
            ? 0
            : Math.round(value / total * 100);
        document.getElementById(ratioIds[index]).textContent = ratio + '%';
    });

    if (participationChart !== null) {
        participationChart.data.datasets[0].data = [...homeData.practices];
        participationChart.update();
    }
};

// ==============================
// 커뮤니티 게시글 데이터
// ==============================

const communityPosts = [];

let currentPage = 1;
let hasNextPage = true;
let isPostLoading = false;

// 커뮤니티 게시글 조회
const fetchCommunityPosts = async () => {

    // 중복 요청 및 마지막 페이지 확인
    if (isPostLoading || !hasNextPage) return;

    isPostLoading = true;

    try {
        const response = await fetch(`/home/community?page=${currentPage}`);
        if (!response.ok) {
            throw new Error('게시글 조회 실패');
        }

        const data = await response.json();

        // 마지막 페이지 확인
        if (data.length < 10) {
            hasNextPage = false;
        }

        // 기존 배열에 조회한 게시글 추가
        communityPosts.push(...data);

        // 다음 조회 페이지 증가
        currentPage++;

    } catch (error) {
        console.error('커뮤니티 게시글 조회 오류:', error);
    } finally {
        isPostLoading = false;
    }
};

// ==============================
// 커뮤니티 게시글 카드 생성
// ==============================

// 커뮤니티 게시글 카드 생성
const createCommunityCard = (post) => {

    const card = document.createElement('article');
    card.className = 'community-card';

    // 게시판 카테고리
    const tag = document.createElement('span');
    tag.className = 'tag';
    tag.textContent = post.categoryName;

    // 기본 새싹 이미지 생성
    const createPlaceholder = () => {
        const placeholder = document.createElement('div');
        placeholder.className = 'card-photo card-photo-placeholder';
        placeholder.innerHTML = `
            <svg xmlns="http://www.w3.org/2000/svg"
                width="34" height="34" viewBox="0 0 24 24"
                fill="none" stroke="currentColor"
                stroke-width="1.7" stroke-linecap="round"
                stroke-linejoin="round" aria-hidden="true">
                <path d="M12 22v-8"/>
                <path d="M12 14C12 7 7 5 3 5c0 5 2 9 9 9Z"/>
                <path d="M12 17c0-5 4-8 9-8 0 5-2 8-9 8Z"/>
            </svg>
        `;

        return placeholder;
    };

    // 대표 이미지
    let photo;

    if (post.firstPhotoRename) {
        photo = document.createElement('img');
        photo.className = 'card-photo';
        photo.src = `/community/image/${encodeURIComponent(post.firstPhotoRename)}`;
        photo.alt = '게시글 대표 이미지';

        // 이미지 로딩 실패 시 기본 이미지 표시
        photo.addEventListener('error', () => {
            photo.replaceWith(createPlaceholder());
        });
    } else {
        photo = createPlaceholder();
    }

    // 게시글 제목
    const title = document.createElement('h3');
    title.textContent = post.boardTitle;

    // 게시글 하단 정보
    const meta = document.createElement('div');
    meta.className = 'card-meta';

    // 작성자 닉네임
    const nickname = document.createElement('span');
    nickname.className = 'nickname';
    nickname.textContent = post.memberNickname;

    // 좋아요 및 댓글 영역
    const reactions = document.createElement('div');
    reactions.className = 'card-reactions';

    // 좋아요 수
    const likes = document.createElement('span');
    likes.className = 'likes';
    likes.textContent = `♡ ${post.likeCount}`;

    // 댓글 수
    const replies = document.createElement('span');
    replies.className = 'replies';
    replies.textContent = `💬 ${post.replyCount}`;

    reactions.append(likes, replies);
    meta.append(nickname, reactions);

    // 카드 구성
    card.append(tag, photo, title, meta);

    // 게시글 상세 페이지 이동
    const openPost = () => {
        location.href = `/community/detail?boardNo=${post.boardNo}`;
    };

    card.addEventListener('click', openPost);

    // 키보드 접근 지원
    card.tabIndex = 0;
    card.setAttribute('role', 'link');

    card.addEventListener('keydown', (event) => {
        if (event.key === 'Enter') {
            openPost();
        }
    });

    return card;
};


// 게시글 카드 화면 표시
const renderCommunityPosts = () => {

    const track = document.getElementById('communityTrack');

    track.replaceChildren();

    const count = Math.min(3, communityPosts.length);

    for (let i = 0; i < count; i++) {

        const index = (currentPost + i) % communityPosts.length;
        const card = createCommunityCard(communityPosts[index]);

        track.appendChild(card);
    }
};


// ==============================
// 커뮤니티 자동 전환
// ==============================

// 다음 게시글 표시
// 다음 게시글 슬라이드
const showNextPosts = async () => {

    if (isPostChanging || communityPosts.length < 2) return;

    const track = document.getElementById('communityTrack');

    isPostChanging = true;

    // 남은 게시글이 부족하면 다음 페이지 조회
    if (hasNextPage && currentPost + track.children.length >= communityPosts.length - 2) {
        await fetchCommunityPosts();
    }

    // 다음 페이지 조회에 실패한 경우 다음 전환에서 재시도
    if (hasNextPage && currentPost + track.children.length >= communityPosts.length) {
        isPostChanging = false;
        return;
    }

    const nextIndex = (currentPost + track.children.length) % communityPosts.length;

    const nextCard = createCommunityCard(communityPosts[nextIndex]);

    track.appendChild(nextCard);
    track.classList.add('is-sliding');

    setTimeout(() => {

        track.style.transition = 'none';

        track.firstElementChild.remove();

        currentPost = (currentPost + 1) % communityPosts.length;

        track.classList.remove('is-sliding');

        void track.offsetWidth;

        track.style.transition = '';

        isPostChanging = false;

    }, 600);
};

// 이전 게시글 표시
const showPrevPosts = () => {

    if (isPostChanging || communityPosts.length < 2) return;
	if (currentPost === 0 && hasNextPage) return;

    const track = document.getElementById('communityTrack');

    isPostChanging = true;

    // 왼쪽에 이전 게시글 추가
    const prevIndex = (currentPost - 1 + communityPosts.length) % communityPosts.length;
    const prevCard = createCommunityCard(communityPosts[prevIndex]);

    track.style.transition = 'none';

    track.prepend(prevCard);
    track.classList.add('is-prev-ready');

    void track.offsetWidth;

    track.style.transition = '';

    track.classList.remove('is-prev-ready');
    track.classList.add('is-sliding-prev');

    setTimeout(() => {

        track.lastElementChild.remove();

        currentPost = prevIndex;

        track.classList.remove('is-sliding-prev');

        isPostChanging = false;

    }, 600);
};

// 이전 게시글 버튼
document.getElementById('prevPost').addEventListener('click', () => {

    if (isPostChanging) return;

    showPrevPosts();

    if (!isPostPaused) startPostTimer();
});

// 다음 게시글 버튼
document.getElementById('nextPost').addEventListener('click', () => {

    if (isPostChanging) return;

    showNextPosts();

    if (!isPostPaused) startPostTimer();
});

// 게시글 자동 전환 시작
const startPostTimer = () => {

    clearInterval(postTimer);

    if (isPostPaused) return;

    postTimer = setInterval(() => {
        showNextPosts();
    }, postInterval);
};


// 게시글 자동 전환 중지
const stopPostTimer = () => {
    clearInterval(postTimer);
    postTimer = null;
};


// 게시글 재생 및 일시정지 버튼 변경
const updatePostPauseButton = () => {
    const button = document.getElementById('postPause');

    button.classList.toggle('is-paused', isPostPaused);

    if (isPostPaused) {
        button.innerHTML = `
            <svg class="control-icon" viewBox="0 0 24 24" aria-hidden="true">
                <path d="M8 5 L19 12 L8 19 Z"/>
            </svg>
        `;
        button.setAttribute('aria-label', '게시글 자동 전환 재생');
        button.title = '재생';

    } else {
        button.innerHTML = `
            <svg class="control-icon" viewBox="0 0 24 24" aria-hidden="true">
                <rect x="6" y="5" width="4" height="14" rx="1"/>
                <rect x="14" y="5" width="4" height="14" rx="1"/>
            </svg>
        `;
        button.setAttribute('aria-label', '게시글 자동 전환 일시정지');
        button.title = '일시정지';
    }
};


// 게시글 자동 전환 버튼
document.getElementById('postPause').addEventListener('click', () => {

    isPostPaused = !isPostPaused;

    if (isPostPaused) {
        stopPostTimer();
    } else {
        startPostTimer();
    }
    updatePostPauseButton();
});


// ==============================
// 실천 데이터 화면 갱신
// ==============================

<<<<<<< HEAD
// 매번 기준값과 DB 집계를 다시 합산한다. 회원 포인트와 참여 비율은 그대로 둔다.
const refreshHomeData = async () => {
    try {
        const response = await fetch('/api/iot/summary', {
            cache: 'no-store', credentials: 'omit', signal: AbortSignal.timeout(4500)
        });
        if (!response.ok) throw new Error('IoT summary unavailable');
        const rows = await response.json();
        const carbon = [...demoBase];
        let events = 0;
        let latest = 0;
        for (const row of rows) {
            const index = iotCategories.indexOf(row.category);
            if (index < 0) continue;
            carbon[index] += row.amount;
            events += row.events;
            latest += row.latest;
        }
        homeData.carbon = carbon;
        homeData.iotEvents = events;
        homeData.latestCarbon = latest;
        iotStatus = 'LIVE';
        updateMetrics();
        if (currentChart === 0 && impactChart) {
            impactChart.data.datasets[0].data = [...carbon];
            impactChart.update('none');
        }
    } catch {
        iotStatus = '연결 대기';
    } finally {
        if (currentChart === 0) updateChartInfo();
        setTimeout(refreshHomeData, 5000);
    }
=======
const refreshHomeData = () => {

    updateMetrics();
    updateParticipation();

>>>>>>> 9736320f79b29053ebf6fec12eb1682f897ec232
};

// ==============================
// 홈페이지 초기 실행
// ==============================

// 사용자 애니메이션 감소 설정 확인
const reduceMotion = window.matchMedia(
    '(prefers-reduced-motion: reduce)'
).matches;

if (reduceMotion) {
    isPostPaused = true;
}

// 메인 차트 초기 생성
impactChart = createCarbonChart();

// 실시간 수치 초기 표시
updateLiveMetrics();

// 실시간 시연 데이터 자동 갱신
startLiveTimer();

// 전체 실천 현황 표시
updateMetrics();

// 반원형 도넛 차트 생성
createParticipationChart();
updateParticipation();

// 자동 전환 버튼 초기 상태
updatePostPauseButton();

// 커뮤니티 초기 실행
const initCommunity = async () => {
    await fetchCommunityPosts();
    renderCommunityPosts();
    if (communityPosts.length > 1) {
        startPostTimer();
    }
};

initCommunity();
refreshHomeData();
