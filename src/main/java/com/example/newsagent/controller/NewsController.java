package com.example.newsagent.controller;

import com.example.newsagent.dto.NewsItemDto;
import com.example.newsagent.service.ArticleContentService;
import com.example.newsagent.service.CurrentUserService;
import com.example.newsagent.service.MemoryService;
import com.example.newsagent.service.NewsService;
import com.example.newsagent.service.PreferenceService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class NewsController {
    private final CurrentUserService currentUserService;
    private final NewsService newsService;
    private final MemoryService memoryService;
    private final PreferenceService preferenceService;

    public NewsController(CurrentUserService currentUserService, NewsService newsService,
                          MemoryService memoryService, PreferenceService preferenceService) {
        this.currentUserService = currentUserService;
        this.newsService = newsService;
        this.memoryService = memoryService;
        this.preferenceService = preferenceService;
    }

    @GetMapping("/news")
    public String news(@RequestParam(defaultValue = "全部") String category,
                       @RequestParam(defaultValue = "1") int batch,
                       @RequestParam(defaultValue = "false") boolean refresh, Model model) {
        var user = currentUserService.require();
        String selectedCategory = NewsService.normalizeCategory(category);
        int selectedBatch = NewsService.normalizeBatch(batch);
        model.addAttribute("categories", NewsService.CATEGORIES);
        model.addAttribute("selectedCategory", selectedCategory);
        model.addAttribute("selectedBatch", selectedBatch);
        model.addAttribute("nextBatch", selectedBatch >= NewsService.MAX_FEED_BATCH ? 1 : selectedBatch + 1);
        model.addAttribute("feedRefreshed", refresh);
        try {
            model.addAttribute("news", newsService.list(user.getId(), selectedCategory, selectedBatch, refresh));
        } catch (Exception e) {
            model.addAttribute("error", "新闻刷新失败，已展示最近缓存：" + e.getMessage());
            model.addAttribute("news", newsService.cachedList(user.getId(), selectedCategory));
        }
        return "news";
    }

    @GetMapping("/news/detail")
    public String detail(@RequestParam String url,
                         @RequestParam(required = false) String returnCategory,
                         @RequestParam(defaultValue = "1") int returnBatch,
                         Model model) {
        var user = currentUserService.require();
        NewsItemDto article = newsService.article(url);
        try { memoryService.recordReadAndIndex(user.getId(), article); }
        catch (Exception e) { model.addAttribute("featureWarning", "文章可阅读，但向量索引暂不可用：" + e.getMessage()); }
        model.addAttribute("article", article);
        String resolvedReturnCategory = returnCategory == null || returnCategory.isBlank()
                ? NewsService.normalizeCategory(article.broadCategory())
                : NewsService.normalizeCategory(returnCategory);
        model.addAttribute("returnCategory", resolvedReturnCategory);
        model.addAttribute("returnBatch", NewsService.normalizeBatch(returnBatch));
        model.addAttribute("summaryFallback", ArticleContentService.isSummaryOnlySource(article.contentSource()));
        model.addAttribute("originalUrlAvailable", article.url() != null
                && (article.url().startsWith("http://") || article.url().startsWith("https://")));
        return "detail";
    }

    @PostMapping("/news/dislike")
    public String dislike(@RequestParam String keyword, @RequestParam String broadCategory,
                          @RequestParam(defaultValue = "") String title,
                          @RequestParam(defaultValue = "") String description,
                          @RequestParam(defaultValue = "全部") String returnCategory, RedirectAttributes attributes) {
        String storedKeyword = preferenceService.block(currentUserService.require().getId(), keyword, broadCategory,
                title, description);
        attributes.addFlashAttribute("success", "已记录“不感兴趣”：" + storedKeyword);
        return "redirect:/news?category=" + java.net.URLEncoder.encode(returnCategory, java.nio.charset.StandardCharsets.UTF_8);
    }
}
