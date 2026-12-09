package semi.project.product.controller;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import java.io.UncheckedIOException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.SessionAttribute;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import lombok.RequiredArgsConstructor;
import semi.project.member.model.vo.Member;
import semi.project.product.model.vo.Product;
import semi.project.product.service.ProductService;

@Controller
@RequiredArgsConstructor
public class ProductController {
	private final ProductService pService;

	private static final int PAGE_SIZE = 9;
	private final List<String> categories = List.of("패션용품", "생활용품", "욕실용품", "주방용품");

	private String productCategory(Product product) {
		String category = "all";
		
		switch(product.getCategoryNo().intValue()) {
		case 1:
			category = "패션용품";
			break;
		case 2:
			category = "생활용품";
			break;
		case 3:
			category = "욕실용품";
			break;
		case 4:
			category = "주방용품";
			break;
		}
		
		return category;
	}

	@PostMapping("/product/like")
	public String setLiked(@RequestParam("productNo") Long productNo,
			@RequestParam("liked") boolean liked,
			@RequestParam(name = "page", defaultValue = "1") int page,
			@RequestParam(name = "category", defaultValue = "all") String category,
			@RequestParam(name = "keyword", defaultValue = "") String keyword,
			@RequestParam(name = "searchType", defaultValue = "all") String searchType,
			@SessionAttribute(name = "loginUser", required = false) Member loginUser,
			RedirectAttributes redirectAttributes) {
		if (loginUser == null) {
			return "redirect:/member/login";
		}

		try {
			pService.setLiked(productNo, loginUser.getMemberNo(), liked);
		} catch (UncheckedIOException exception) {
			redirectAttributes.addFlashAttribute("productLikeUnavailable", true);
		}
		redirectAttributes.addAttribute("page", page);
		redirectAttributes.addAttribute("category", category);
		redirectAttributes.addAttribute("keyword", keyword);
		redirectAttributes.addAttribute("searchType", searchType);
		return "redirect:/product/list";
	}

	@GetMapping({ "/product", "/product/list", "/product/detail" })
	public String productList(@RequestParam(name = "page", defaultValue = "1") int page,
			@RequestParam(name = "category", defaultValue = "all") String category,
			@RequestParam(name = "keyword", defaultValue = "") String keyword,
			@RequestParam(name = "searchType", defaultValue = "all") String searchType,
			@SessionAttribute(name = "loginUser", required = false) Member loginUser, Model model) {
		Integer memberNo = loginUser == null ? null : loginUser.getMemberNo();
		List<Product> products;
		boolean likesAvailable = true;
		try {
			products = pService.selectCatalog(memberNo);
		} catch (UncheckedIOException exception) {
			products = pService.selectAllProduct();
			likesAvailable = false;
		}
		model.addAttribute("likesAvailable", likesAvailable);
		Map<Long, String> productCategories = products.stream().collect(Collectors.toMap(
				Product::getProductNo, this::productCategory, (first, second) -> first));

		//System.out.println(products);
		//System.out.println(productCategories);
		String selectedCategory = categories.contains(category) ? category : "all";
		//System.out.println("@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@@");
		//System.out.println(selectedCategory);
		String normalizedKeyword = keyword.trim().toLowerCase(Locale.ROOT);
		String selectedSearchType = List.of("all", "name", "detail").contains(searchType) ? searchType : "all";
		
		List<Product> filtered = products.stream()
				.filter(product -> "all".equals(selectedCategory)
						|| selectedCategory.equals(productCategory(product)))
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
		model.addAttribute("productCategories", productCategories);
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
