package semi.project.product.controller;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import lombok.RequiredArgsConstructor;
import semi.project.product.model.vo.Product;
import semi.project.product.service.ProductService;

@Controller
@RequiredArgsConstructor
public class ProductController {
	private final ProductService pService;

	private static final int PAGE_SIZE = 9;
	private final List<String> categories = List.of("생활용품", "주방용품", "패션", "세제·청소");

	private String categoryName(Long categoryNo) {
		if (categoryNo == null) return "";
		int index = categoryNo.intValue() - 1;
		return index >= 0 && index < categories.size() ? categories.get(index) : "";
	}

	@GetMapping({ "/product", "/product/list", "/product/detail" })
	public String productList(@RequestParam(name = "page", defaultValue = "1") int page,
			@RequestParam(name = "category", defaultValue = "all") String category,
			@RequestParam(name = "keyword", defaultValue = "") String keyword,
			@RequestParam(name = "searchType", defaultValue = "all") String searchType, Model model) {
		ArrayList<Product> pList = pService.selectAllProduct();
		
		String selectedCategory = categories.contains(category) ? category : "all";
		String normalizedKeyword = keyword.trim().toLowerCase(Locale.ROOT);
		String selectedSearchType = List.of("all", "name", "detail").contains(searchType) ? searchType : "all";
		
		List<Product> filtered = pList.stream()
				.filter(product -> "all".equals(selectedCategory)
						|| selectedCategory.equals(categoryName(product.getCategoryNo())))
				.filter(product -> normalizedKeyword.isEmpty()
						|| (List.of("all", "name").contains(selectedSearchType) && product.getProductName() != null
								&& product.getProductName().toLowerCase(Locale.ROOT).contains(normalizedKeyword))
						|| (List.of("all", "detail").contains(selectedSearchType) && product.getProductDetail() != null
								&& product.getProductDetail().toLowerCase(Locale.ROOT).contains(normalizedKeyword)))
				.toList();

		int totalPages = (filtered.size() + PAGE_SIZE - 1) / PAGE_SIZE;
		int currentPage = Math.max(1, Math.min(page, Math.max(totalPages, 1)));

		int fromIndex = (currentPage - 1) * PAGE_SIZE;
		int toIndex = Math.min(fromIndex + PAGE_SIZE, filtered.size());

		List<Product> pageList = filtered.subList(fromIndex, toIndex);
		int startPage = ((currentPage - 1) / 5) * 5 + 1;
		int endPage = Math.min(startPage + 4, totalPages);
		model.addAttribute("productCount", filtered.size());
		model.addAttribute("startPage", startPage);
		model.addAttribute("endPage", endPage);

		model.addAttribute("products", pageList);
		model.addAttribute("categories", categories);
		model.addAttribute("selectedCategory", selectedCategory);
		model.addAttribute("keyword", keyword);
		model.addAttribute("searchType", selectedSearchType);
		model.addAttribute("currentPage", currentPage);
		model.addAttribute("totalPages", totalPages);
		model.addAttribute("pageNumbers",
		        IntStream.rangeClosed(startPage, endPage).boxed().toList());
		
		return "views/product/list";
	}

}
