package semi.project.product.service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;

import org.springframework.beans.factory.annotation.Value;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import lombok.RequiredArgsConstructor;
import semi.project.product.model.mapper.ProductMapper;
import semi.project.product.model.vo.Product;
import semi.project.product.model.vo.ProductCategory;

@Service
@RequiredArgsConstructor
public class ProductService {
	private final ProductMapper mapper;

	@Value("${product.likes.path:${user.home}/.ecogg/product-likes}")
	private Path likesDirectory;

	public ArrayList<Product> selectAllProduct() {
		return mapper.selectAllProduct();
	}

	public ArrayList<Product> selectCatalog(Integer memberNo) {
		var products = mapper.selectAllProduct();
		for (Product product : products) {
			Path directory = likesDirectory.resolve(product.getProductNo().toString());
			long count = 0;
			boolean liked = false;
			try (var entries = Files.newDirectoryStream(directory, "*.like")) {
				for (Path entry : entries) {
					count++;
					if (memberNo != null && entry.getFileName().toString().equals(memberNo + ".like")) {
						liked = true;
					}
				}
			} catch (NoSuchFileException empty) {
				// A product gets its directory on its first like.
			} catch (IOException error) {
				throw new UncheckedIOException(error);
			}
			product.setLikeCount(count);
			product.setLiked(liked);
		}
		products.sort(Comparator.comparingLong(Product::getLikeCount)
				.thenComparing(Product::getProductNo).reversed());
		return products;
	}

	@Transactional
	public void setLiked(Long productNo, int memberNo, boolean liked) {
		// Serialize changes to a product's likes while checking that the product is still active.
		if (mapper.lockActiveProduct(productNo) == null) {
			return;
		}
		Path directory = likesDirectory.resolve(productNo.toString());
		Path entry = directory.resolve(memberNo + ".like");
		try {
			if (liked) {
				Files.createDirectories(directory);
				Files.createFile(entry);
			} else {
				Files.deleteIfExists(entry);
			}
		} catch (FileAlreadyExistsException alreadyLiked) {
			// Repeating a like keeps the same membership.
		} catch (IOException error) {
			throw new UncheckedIOException(error);
		}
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
