package semi.project.common;

import semi.project.practice.model.vo.PageInfo;

public class Pagination {

    public static PageInfo getPageInfo(int currentPage, int listCount, int boardLimit) {

        int pageLimit = 5;

        int maxPage = Math.max(1, (int)Math.ceil((double)listCount / boardLimit));

        currentPage = Math.max(1, Math.min(currentPage, maxPage));

        int startPage = (currentPage - 1) / pageLimit * pageLimit + 1;

        int endPage = startPage + pageLimit - 1;

        if(endPage > maxPage) {
            endPage = maxPage;
        }

        return new PageInfo(currentPage, listCount, pageLimit,
                            maxPage, startPage, endPage, boardLimit);
    }
}