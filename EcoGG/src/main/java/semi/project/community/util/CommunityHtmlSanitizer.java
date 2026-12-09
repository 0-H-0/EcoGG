package semi.project.community.util;

import java.util.List;
import java.util.regex.Pattern;

import org.jsoup.Jsoup;
import org.jsoup.nodes.TextNode;
import org.owasp.html.CssSchema;
import org.owasp.html.HtmlPolicyBuilder;
import org.owasp.html.PolicyFactory;

public final class CommunityHtmlSanitizer {

	private CommunityHtmlSanitizer() {
	}

	// 허용할 CSS 속성
	private static final CssSchema CSS_SCHEMA = CssSchema.withProperties(List.of("color", "background-color",
			"font-family", "font-size", "font-weight", "font-style", "text-decoration", "text-align", "vertical-align",
			"line-height", "rgb()", "rgba()", "hsl()", "hsla()"));

	// 허용할 HTML 태그 및 속성
	private static final PolicyFactory POLICY = new HtmlPolicyBuilder()

			.allowElements("p", "div", "span", "br", "hr", "b", "strong", "i", "em", "u", "s", "strike", "del", "h1",
					"h2", "h3", "h4", "h5", "h6", "ul", "ol", "li", "blockquote", "pre", "code", "table", "thead",
					"tbody", "tfoot", "tr", "th", "td", "a")

			.allowAttributes("colspan", "rowspan").onElements("th", "td")

			.allowAttributes("href").onElements("a")

			.allowUrlProtocols("http", "https", "mailto")

			.allowStyling(CSS_SCHEMA)

			.toFactory();

	// 위험한 HTML 제거
	public static String sanitize(String html) {

		if (html == null) {
			return "";
		}

		return POLICY.sanitize(html);
	}

	// 본문 이미지가 포함된 HTML 정제
	public static String sanitizeWithImages(String html) {

		if (html == null) {
			return "";
		}

		return POLICY_WITH_IMAGES.sanitize(html);
	}

	// HTML에서 실제 텍스트 추출
	public static String extractText(String html) {

		if (html == null) {
			return "";
		}

		StringBuilder text = new StringBuilder();

		Jsoup.parseBodyFragment(html).body().traverse((node, depth) -> {

			if (node instanceof TextNode textNode) {

				text.append(textNode.getWholeText());

			}

		});

		return text.toString();
	}

	// 허용할 이미지 주소 형식
	private static final Pattern IMAGE_SRC_PATTERN = Pattern.compile("/community/image/" + "[0-9a-f]{8}-"
			+ "[0-9a-f]{4}-" + "[0-9a-f]{4}-" + "[0-9a-f]{4}-" + "[0-9a-f]{12}" + "\\.(jpg|jpeg|png|gif|webp)");

	// 이미지 전용 HTML 정책
	private static final PolicyFactory IMAGE_POLICY = new HtmlPolicyBuilder()

			.allowElements("img")

			.allowAttributes("src").matching(IMAGE_SRC_PATTERN).onElements("img")

			.allowAttributes("width", "height").matching(Pattern.compile("[1-9][0-9]{0,3}")).onElements("img")

			.allowAttributes("alt").onElements("img")

			.toFactory();

	// 기존 HTML 정책과 이미지 정책 결합
	private static final PolicyFactory POLICY_WITH_IMAGES = POLICY.and(IMAGE_POLICY);
}