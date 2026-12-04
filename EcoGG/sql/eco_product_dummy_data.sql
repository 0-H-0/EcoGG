-- ECO_PRODUCT 더미 데이터 (Oracle)
-- PRODUCT_NO는 캡처처럼 직접 지정합니다. 기존 데이터와 번호가 겹치면 시작 번호를 조정하세요.
-- CATEGORY_NO: 패션용품=1, 생활용품=2, 욕실용품=3, 주방용품=4

INSERT ALL
  INTO ECO_PRODUCT (PRODUCT_NO, CATEGORY_NO, PRODUCT_NAME, PRODUCT_DETAIL, PRODUCT_URL, PRODUCT_IMAGE, REG_DATE, PRODUCT_STATUS)
    VALUES (21, 1, '업사이클링 에센셜 백팩', '버려지는 자원을 새롭게 활용해 만든 업사이클링 백팩입니다.', NULL, '/images/products/업사이클링 에센셜 백팩.png', SYSDATE, 'Y')
  INTO ECO_PRODUCT (PRODUCT_NO, CATEGORY_NO, PRODUCT_NAME, PRODUCT_DETAIL, PRODUCT_URL, PRODUCT_IMAGE, REG_DATE, PRODUCT_STATUS)
    VALUES (22, 1, '업사이클링 카드홀더', '재활용 소재를 활용해 가볍고 실용적으로 만든 카드홀더입니다.', NULL, '/images/products/업사이클링 카드홀더.png', SYSDATE, 'Y')
  INTO ECO_PRODUCT (PRODUCT_NO, CATEGORY_NO, PRODUCT_NAME, PRODUCT_DETAIL, PRODUCT_URL, PRODUCT_IMAGE, REG_DATE, PRODUCT_STATUS)
    VALUES (23, 1, '업사이클링 키케이스', '업사이클링 소재로 제작한 일상용 키케이스입니다.', NULL, '/images/products/업사이클링 키케이스.png', SYSDATE, 'Y')
  INTO ECO_PRODUCT (PRODUCT_NO, CATEGORY_NO, PRODUCT_NAME, PRODUCT_DETAIL, PRODUCT_URL, PRODUCT_IMAGE, REG_DATE, PRODUCT_STATUS)
    VALUES (24, 1, '업사이클링 헤어밴드', '자원을 다시 활용해 만든 편안한 업사이클링 헤어밴드입니다.', NULL, '/images/products/업사이클링 헤어밴드.png', SYSDATE, 'Y')

  INTO ECO_PRODUCT (PRODUCT_NO, CATEGORY_NO, PRODUCT_NAME, PRODUCT_DETAIL, PRODUCT_URL, PRODUCT_IMAGE, REG_DATE, PRODUCT_STATUS)
    VALUES (25, 2, '리필티슈 케이스', '리필형 티슈를 넣어 반복해서 사용할 수 있는 티슈 케이스입니다.', NULL, '/images/products/리필티슈 케이스.png', SYSDATE, 'Y')
  INTO ECO_PRODUCT (PRODUCT_NO, CATEGORY_NO, PRODUCT_NAME, PRODUCT_DETAIL, PRODUCT_URL, PRODUCT_IMAGE, REG_DATE, PRODUCT_STATUS)
    VALUES (26, 2, '먼지없는 친환경 화장지', '먼지가 적은 친환경 소재 화장지입니다.', NULL, '/images/products/먼지없는 친환경 화장지.png', SYSDATE, 'Y')
  INTO ECO_PRODUCT (PRODUCT_NO, CATEGORY_NO, PRODUCT_NAME, PRODUCT_DETAIL, PRODUCT_URL, PRODUCT_IMAGE, REG_DATE, PRODUCT_STATUS)
    VALUES (27, 2, '친환경 각티슈', '일상에서 편리하게 사용하는 친환경 각티슈입니다.', NULL, '/images/products/친환경 각티슈.png', SYSDATE, 'Y')
  INTO ECO_PRODUCT (PRODUCT_NO, CATEGORY_NO, PRODUCT_NAME, PRODUCT_DETAIL, PRODUCT_URL, PRODUCT_IMAGE, REG_DATE, PRODUCT_STATUS)
    VALUES (28, 2, '친환경 물티슈', '친환경 소재를 고려해 만든 휴대용 물티슈입니다.', NULL, '/images/products/친환경 물티슈.png', SYSDATE, 'Y')

  INTO ECO_PRODUCT (PRODUCT_NO, CATEGORY_NO, PRODUCT_NAME, PRODUCT_DETAIL, PRODUCT_URL, PRODUCT_IMAGE, REG_DATE, PRODUCT_STATUS)
    VALUES (29, 3, '대나무 치간칫솔', '대나무 소재 손잡이를 사용한 치간 관리용 칫솔입니다.', NULL, '/images/products/대나무 치간칫솔.png', SYSDATE, 'Y')
  INTO ECO_PRODUCT (PRODUCT_NO, CATEGORY_NO, PRODUCT_NAME, PRODUCT_DETAIL, PRODUCT_URL, PRODUCT_IMAGE, REG_DATE, PRODUCT_STATUS)
    VALUES (30, 3, '자연소재 규조토 비누받침대', '자연소재 규조토로 만든 비누받침대입니다.', NULL, '/images/products/자연소재 규조토 비누받침대.png', SYSDATE, 'Y')
  INTO ECO_PRODUCT (PRODUCT_NO, CATEGORY_NO, PRODUCT_NAME, PRODUCT_DETAIL, PRODUCT_URL, PRODUCT_IMAGE, REG_DATE, PRODUCT_STATUS)
    VALUES (31, 3, '자연소재 규조토 칫솔꽂이', '자연소재 규조토를 사용한 칫솔꽂이입니다.', NULL, '/images/products/자연소재 규조토 칫솔꽂이.png', SYSDATE, 'Y')
  INTO ECO_PRODUCT (PRODUCT_NO, CATEGORY_NO, PRODUCT_NAME, PRODUCT_DETAIL, PRODUCT_URL, PRODUCT_IMAGE, REG_DATE, PRODUCT_STATUS)
    VALUES (32, 3, '천연 고체샴푸', '플라스틱 용기 사용을 줄이는 데 도움이 되는 고체형 샴푸입니다.', NULL, '/images/products/천연 고체샴푸.png', SYSDATE, 'Y')
  INTO ECO_PRODUCT (PRODUCT_NO, CATEGORY_NO, PRODUCT_NAME, PRODUCT_DETAIL, PRODUCT_URL, PRODUCT_IMAGE, REG_DATE, PRODUCT_STATUS)
    VALUES (33, 3, '천연소제 비누망', '비누를 담아 거품 내고 보관하기 좋은 천연소재 비누망입니다.', NULL, '/images/products/천연소제 비누망.png', SYSDATE, 'Y')
  INTO ECO_PRODUCT (PRODUCT_NO, CATEGORY_NO, PRODUCT_NAME, PRODUCT_DETAIL, PRODUCT_URL, PRODUCT_IMAGE, REG_DATE, PRODUCT_STATUS)
    VALUES (34, 3, '친환경 대나무 칫솔', '대나무 손잡이를 사용한 친환경 칫솔입니다.', NULL, '/images/products/친환경 대나무 칫솔.png', SYSDATE, 'Y')

  INTO ECO_PRODUCT (PRODUCT_NO, CATEGORY_NO, PRODUCT_NAME, PRODUCT_DETAIL, PRODUCT_URL, PRODUCT_IMAGE, REG_DATE, PRODUCT_STATUS)
    VALUES (35, 4, '자연분해 커피스틱', '사용 후 자연분해를 고려한 커피스틱입니다.', NULL, '/images/products/자연분해 커피스틱.png', SYSDATE, 'Y')
  INTO ECO_PRODUCT (PRODUCT_NO, CATEGORY_NO, PRODUCT_NAME, PRODUCT_DETAIL, PRODUCT_URL, PRODUCT_IMAGE, REG_DATE, PRODUCT_STATUS)
    VALUES (36, 4, '자연분해 핸드드립 커피필터', '핸드드립 커피를 간편하게 즐길 수 있는 자연분해 필터입니다.', NULL, '/images/products/자연분해 핸드드립 커피필터.png', SYSDATE, 'Y')
  INTO ECO_PRODUCT (PRODUCT_NO, CATEGORY_NO, PRODUCT_NAME, PRODUCT_DETAIL, PRODUCT_URL, PRODUCT_IMAGE, REG_DATE, PRODUCT_STATUS)
    VALUES (37, 4, '천연 수세미', '천연 소재로 만든 주방용 수세미입니다.', NULL, '/images/products/천연 수세미.png', SYSDATE, 'Y')
  INTO ECO_PRODUCT (PRODUCT_NO, CATEGORY_NO, PRODUCT_NAME, PRODUCT_DETAIL, PRODUCT_URL, PRODUCT_IMAGE, REG_DATE, PRODUCT_STATUS)
    VALUES (38, 4, '친환경 도마', '친환경 소재를 고려해 만든 주방 도마입니다.', NULL, '/images/products/친환경 도마.png', SYSDATE, 'Y')
  INTO ECO_PRODUCT (PRODUCT_NO, CATEGORY_NO, PRODUCT_NAME, PRODUCT_DETAIL, PRODUCT_URL, PRODUCT_IMAGE, REG_DATE, PRODUCT_STATUS)
    VALUES (39, 4, '친환경 키친타월', '주방에서 다양하게 사용하는 친환경 키친타월입니다.', NULL, '/images/products/친환경 키친타월.png', SYSDATE, 'Y')
  INTO ECO_PRODUCT (PRODUCT_NO, CATEGORY_NO, PRODUCT_NAME, PRODUCT_DETAIL, PRODUCT_URL, PRODUCT_IMAGE, REG_DATE, PRODUCT_STATUS)
    VALUES (40, 4, '친환경 행주', '반복해서 세탁해 사용할 수 있는 친환경 행주입니다.', NULL, '/images/products/친환경 행주.png', SYSDATE, 'Y')
SELECT 1 FROM DUAL;

COMMIT;
