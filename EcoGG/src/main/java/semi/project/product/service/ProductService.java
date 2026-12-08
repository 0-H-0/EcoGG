package semi.project.product.service;

import java.util.ArrayList;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;
import semi.project.product.model.mapper.ProductMapper;
import semi.project.product.model.vo.Product;
import semi.project.product.model.vo.ProductCategory;

@Service
@RequiredArgsConstructor
public class ProductService {
	private final ProductMapper mapper;

	public ArrayList<Product> selectAllProduct() {
		return mapper.selectAllProduct();
	}

	public int insertProduct(Product product) {
		return mapper.insertProduct(product);
	}

	public int deleteProduct(Long productNo) {
		return mapper.deleteProduct(productNo);
	}

	public ArrayList<ProductCategory> selectProductCategories() {
		return mapper.selectProductCategories();
	}
	
	
}
