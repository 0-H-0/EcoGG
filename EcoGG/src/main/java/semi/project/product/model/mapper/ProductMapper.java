package semi.project.product.model.mapper;

import java.util.ArrayList;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import semi.project.product.model.vo.Product;
import semi.project.product.model.vo.ProductCategory;

@Mapper
public interface ProductMapper {

	ArrayList<Product> selectAllProduct();

	Long lockActiveProduct(@Param("productNo") Long productNo);

	int insertProduct(Product product);

	int deleteProduct(@Param("productNo") Long productNo);

	ArrayList<ProductCategory> selectProductCategories();

}
