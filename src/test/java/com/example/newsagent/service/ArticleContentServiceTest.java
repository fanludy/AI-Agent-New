package com.example.newsagent.service;

import com.example.newsagent.entity.ArticleCache;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.Objects;

import static org.assertj.core.api.Assertions.assertThat;

class ArticleContentServiceTest {
    private static final String TITLE = "通用新闻正文提取测试";
    private static final String FIRST_PARAGRAPH =
            "第一段正文介绍事件背景与已经公开的事实信息，包含明确的时间、参与方和实施范围，帮助读者理解新闻发生的上下文，同时避免把未经证实的判断写成事实。";
    private static final String SECOND_PARAGRAPH =
            "第二段正文继续说明后续安排、影响范围与需要关注的风险边界，并引用可核验的数据作为依据，使文章形成完整、连续且具有多个自然段的新闻内容。";
    private static final String THIRD_PARAGRAPH =
            "第三段正文补充相关部门的公开回应和下一步计划，提醒读者关注正式渠道发布的信息，不传播未经核实的内容，也不使用模型补写缺失新闻。";
    private static final String OTHER_TITLE = "新能源企业发布全新储能投资计划";
    private static final String OTHER_PARAGRAPH =
            "另一篇文章讨论新能源企业的储能投资计划、项目选址和建设周期，与当前测试文章属于不同的独立新闻叙事。";

    private final ArticleContentService service = new ArticleContentService(new ObjectMapper());

    @Test
    void extractsItempropArticleBody() {
        Document document = articleDocument("<div itemprop='articleBody'><p>" + FIRST_PARAGRAPH
                + "</p><p>" + SECOND_PARAGRAPH + "</p></div>");

        assertFullArticle(service.extractContent(document, "https://example.test/itemprop", TITLE));
    }

    @Test
    void extractsArticleElement() {
        Document document = articleDocument("<article><p>" + FIRST_PARAGRAPH
                + "</p><p>" + SECOND_PARAGRAPH + "</p></article>");

        assertFullArticle(service.extractContent(document, "https://example.test/article", TITLE));
    }

    @Test
    void extractsArticleContentClass() {
        Document document = articleDocument("<div class='article-content'><p>" + FIRST_PARAGRAPH
                + "</p><p>" + SECOND_PARAGRAPH + "</p></div>");

        assertFullArticle(service.extractContent(document, "https://example.test/class", TITLE));
    }

    @Test
    void extractsNestedJsonLdArticleBodyAndMarksStructuredSource() {
        Document document = Jsoup.parse("""
                <html><head><script type="application/ld+json">
                {"@context":"https://schema.org","@graph":[
                  {"@type":"WebPage","name":"页面"},
                  {"@type":["Thing","NewsArticle"],"headline":"通用新闻正文提取测试",
                   "articleBody":"第一段正文介绍事件背景与已经公开的事实信息，包含明确的时间、参与方和实施范围，帮助读者理解新闻发生的上下文，同时避免把未经证实的判断写成事实。\\n\\n第二段正文继续说明后续安排、影响范围与需要关注的风险边界，并引用可核验的数据作为依据，使文章形成完整、连续且具有多个自然段的新闻内容。"}
                ]}
                </script></head><body><h1>通用新闻正文提取测试</h1></body></html>
                """);
        StubArticleContentService stub = new StubArticleContentService(document);

        ArticleContentService.ContentResult result = stub.resolve(remoteArticle("摘要", "",
                ArticleContentService.REMOTE_DESCRIPTION_SOURCE));

        assertThat(result.source()).isEqualTo(ArticleContentService.STRUCTURED_CONTENT_SOURCE);
        assertFullArticle(result.content());
    }

    @Test
    void choosesHighestQualityOfMultipleStandardCandidates() {
        Document document = articleDocument("""
                <div class='article-content'><p>较短候选只是一条提示，但它并不具备足够完整的新闻事实。</p></div>
                <article>
                  <p>%s</p><p>%s</p><p>%s</p>
                </article>
                """.formatted(FIRST_PARAGRAPH, SECOND_PARAGRAPH, THIRD_PARAGRAPH));

        String content = service.extractContent(document, "https://example.test/candidates", TITLE);

        assertThat(content).contains(FIRST_PARAGRAPH, SECOND_PARAGRAPH, THIRD_PARAGRAPH)
                .doesNotContain("较短候选");
    }

    @Test
    void genericDomScoringFindsUnlistedContentContainer() {
        Document document = articleDocument("""
                <div class='report-text'><p>%s</p><p>%s</p></div>
                <div class='link-list'><a href='/1'>栏目一</a><a href='/2'>栏目二</a><a href='/3'>栏目三</a></div>
                """.formatted(FIRST_PARAGRAPH, SECOND_PARAGRAPH));

        assertFullArticle(service.extractContent(document, "https://example.test/generic", TITLE));
    }

    @Test
    void removesRecommendationsAdvertisementsCommentsAndPageChrome() {
        Document document = Jsoup.parse("""
                <html><body>
                  <nav>首页 科技 财经 健康</nav><div class='breadcrumb'>当前位置：新闻 &gt; 正文</div>
                  <article><p>%s</p><div class='advertisement'><p>广告：立即购买</p></div>
                    <p>%s</p><section class='recommend'><p>相关推荐：另一篇新闻</p></section>
                    <div class='comments'><p>评论：用户留言</p></div></article>
                  <footer>版权与网站地图</footer>
                </body></html>
                """.formatted(FIRST_PARAGRAPH, SECOND_PARAGRAPH));

        String content = service.extractContent(document, "https://example.test/clean", TITLE);

        assertFullArticle(content);
        assertThat(content).doesNotContain("首页", "当前位置", "广告", "相关推荐", "评论", "版权");
    }

    @Test
    void rejectsPageContainingOnlyRepeatedTitle() {
        Document document = articleDocument("<article><p>" + TITLE + "</p></article>");

        assertThat(service.extractContent(document, "https://example.test/title-only", TITLE)).isEmpty();
    }

    @Test
    void rejectsContentThatIsOnlyDescription() {
        String description = FIRST_PARAGRAPH + "\n\n" + SECOND_PARAGRAPH;
        Document document = articleDocument("<article><p>" + FIRST_PARAGRAPH
                + "</p><p>" + SECOND_PARAGRAPH + "</p></article>");

        assertThat(service.extractContent(document, "https://example.test/description", TITLE, description)).isEmpty();
        assertThat(service.isValidArticleContent(description, TITLE, description)).isFalse();
    }

    @Test
    void preservesChineseNaturalParagraphs() {
        Document document = articleDocument("<article><p>" + FIRST_PARAGRAPH
                + "</p><p>" + SECOND_PARAGRAPH + "</p><p>" + THIRD_PARAGRAPH + "</p></article>");

        String content = service.extractContent(document, "https://example.test/paragraphs", TITLE);

        assertThat(content).isEqualTo(FIRST_PARAGRAPH + "\n\n" + SECOND_PARAGRAPH + "\n\n" + THIRD_PARAGRAPH);
    }

    @Test
    void usesExplicitDescriptionFallbackWhenNoValidContentExists() {
        StubArticleContentService stub = new StubArticleContentService(articleDocument("<article><p>" + TITLE + "</p></article>"));

        ArticleContentService.ContentResult result = stub.resolve(remoteArticle("这是一段新闻摘要。", "",
                ArticleContentService.REMOTE_DESCRIPTION_SOURCE));

        assertThat(result.source()).isEqualTo(ArticleContentService.DESCRIPTION_FALLBACK_SOURCE);
        assertThat(result.content()).isEqualTo("这是一段新闻摘要。");
    }

    @Test
    void reusesVerifiedFullCacheWithoutFetchingRemotePage() {
        String cached = FIRST_PARAGRAPH + "\n\n" + SECOND_PARAGRAPH;
        StubArticleContentService stub = new StubArticleContentService(articleDocument("<article></article>"));

        ArticleContentService.ContentResult result = stub.resolve(remoteArticle("简短摘要", cached,
                ArticleContentService.CLEAN_CONTENT_SOURCE));

        assertThat(stub.fetchCount).isZero();
        assertThat(result.content()).isEqualTo(cached);
        assertThat(result.source()).isEqualTo(ArticleContentService.CLEAN_CONTENT_SOURCE);
    }

    @Test
    void retriesDescriptionFallbackCacheAndUpgradesToFullContent() {
        Document fullPage = articleDocument("<div class='news_content'><p>" + FIRST_PARAGRAPH
                + "</p><p>" + SECOND_PARAGRAPH + "</p></div>");
        StubArticleContentService stub = new StubArticleContentService(fullPage);

        ArticleContentService.ContentResult result = stub.resolve(remoteArticle("旧摘要", "旧摘要",
                ArticleContentService.DESCRIPTION_FALLBACK_SOURCE));

        assertThat(stub.fetchCount).isEqualTo(1);
        assertThat(result.source()).isEqualTo(ArticleContentService.CLEAN_CONTENT_SOURCE);
        assertFullArticle(result.content());
    }

    @Test
    void requestFailureSafelyFallsBackWithoutRepeatingTitle() {
        ArticleContentService failingService = new ArticleContentService(new ObjectMapper()) {
            @Override
            protected Document fetchDocument(String url) throws IOException {
                throw new IOException("模拟连接超时");
            }
        };

        ArticleContentService.ContentResult result = failingService.resolve(remoteArticle("", TITLE,
                ArticleContentService.DESCRIPTION_FALLBACK_SOURCE));

        assertThat(result.source()).isEqualTo(ArticleContentService.DESCRIPTION_FALLBACK_SOURCE);
        assertThat(result.content()).isEqualTo("暂未获取到完整正文，请通过原文链接查看。");
        assertThat(result.content()).isNotEqualTo(TITLE);
    }

    @Test
    void removesChinesePlatformDeclarationAtTail() {
        Document document = articleDocument("<article><p>" + FIRST_PARAGRAPH + "</p><p>" + SECOND_PARAGRAPH
                + "</p><p>本平台所发布内容仅供信息参考，转载使用需获得授权，相关版权责任由使用者承担，如有侵权请联系服务人员。</p></article>");

        String content = service.extractContent(document, "https://example.test/chinese-notice", TITLE);

        assertFullArticle(content);
        assertThat(content).doesNotContain("仅供信息参考", "侵权请联系", "版权责任");
    }

    @Test
    void removesEnglishNoticeButPreservesEnglishArticleQuote() {
        String quote = "The research team said the new system improved accuracy while keeping the original safety checks in place.";
        String notice = "Notice: content posted on this platform is for information only; copyright and liability remain with the original publisher.";
        Document document = articleDocument("<article><p>" + FIRST_PARAGRAPH + "</p><p>" + quote
                + "</p><p>" + SECOND_PARAGRAPH + "</p><p>" + notice + "</p></article>");

        String content = service.extractContent(document, "https://example.test/english-notice", TITLE);

        assertThat(content).contains(FIRST_PARAGRAPH, quote, SECOND_PARAGRAPH).doesNotContain(notice);
    }

    @Test
    void removesGenericSourceAggregationAtTail() {
        String aggregation = "来源：前沿产业研究院、区域行业协会、公共信息中心";
        Document document = articleDocument("<article><p>" + FIRST_PARAGRAPH + "</p><p>" + SECOND_PARAGRAPH
                + "</p><p>" + aggregation + "</p></article>");

        String content = service.extractContent(document, "https://example.test/source-aggregation", TITLE);

        assertFullArticle(content);
        assertThat(content).doesNotContain(aggregation);
    }

    @Test
    void recommendationHeadingStartsTailBoundary() {
        Document document = articleDocument("<article><p>" + FIRST_PARAGRAPH + "</p><p>" + SECOND_PARAGRAPH
                + "</p><h2>相关推荐</h2><p><a href='/next'>另一篇值得阅读的新闻内容</a></p></article>");

        String content = service.extractContent(document, "https://example.test/recommendation", TITLE);

        assertFullArticle(content);
        assertThat(content).doesNotContain("相关推荐", "另一篇值得阅读");
    }

    @Test
    void parentWithTwoArticlesExtractsOnlyArticleMatchingCurrentTitle() {
        Document document = Jsoup.parse("""
                <html><body><main class='main-content'>
                  <article class='story'><h1>%s</h1><p>%s</p><p>%s</p></article>
                  <article class='story'><h1>%s</h1><p>2026年8月18日 来源：公开信息</p><p>%s</p><p>%s</p></article>
                </main></body></html>
                """.formatted(TITLE, FIRST_PARAGRAPH, SECOND_PARAGRAPH,
                OTHER_TITLE, OTHER_PARAGRAPH, OTHER_PARAGRAPH));

        String content = service.extractContent(document, "https://example.test/two-articles", TITLE);

        assertFullArticle(content);
        assertThat(content).doesNotContain(OTHER_TITLE, OTHER_PARAGRAPH);
    }

    @Test
    void normalSectionHeadingInsideCurrentArticleIsPreserved() {
        String section = "后续影响与风险";
        Document document = articleDocument("<article><p>" + FIRST_PARAGRAPH + "</p><h2>" + section
                + "</h2><p>" + SECOND_PARAGRAPH + "</p><p>" + THIRD_PARAGRAPH + "</p></article>");

        String content = service.extractContent(document, "https://example.test/section-heading", TITLE);

        assertThat(content).contains(FIRST_PARAGRAPH, section, SECOND_PARAGRAPH, THIRD_PARAGRAPH);
    }

    @Test
    void newH2WithFreshMetadataAndNarrativeStopsCurrentArticle() {
        Document document = articleDocument("<article><p>" + FIRST_PARAGRAPH + "</p><p>" + SECOND_PARAGRAPH
                + "</p><h2>" + OTHER_TITLE + "</h2><p>2026年8月18日 来源：公开信息</p><p>"
                + OTHER_PARAGRAPH + "</p><p>" + OTHER_PARAGRAPH + "</p></article>");

        String content = service.extractContent(document, "https://example.test/new-h2", TITLE);

        assertFullArticle(content);
        assertThat(content).doesNotContain(OTHER_TITLE, OTHER_PARAGRAPH, "2026年8月18日");
    }

    @Test
    void newArticleTitleWithoutMetadataStillNeedsMultipleStructuralSignals() {
        Document document = articleDocument("<article><p>" + FIRST_PARAGRAPH + "</p><p>" + SECOND_PARAGRAPH
                + "</p><h2>" + OTHER_TITLE + "</h2><p>" + OTHER_PARAGRAPH + "</p><p>"
                + OTHER_PARAGRAPH + "</p></article>");

        String content = service.extractContent(document, "https://example.test/new-h2-no-meta", TITLE);

        assertFullArticle(content);
        assertThat(content).doesNotContain(OTHER_TITLE, OTHER_PARAGRAPH);
    }

    @Test
    void companyStatementAndMessageSourceSentenceRemainNormalBody() {
        String companyStatement = "该公司声明，新产品仍会按照既定安全标准推进测试，并将及时公开可核验的技术数据和后续安排。";
        String sourceSentence = "消息来源称，项目团队已经完成第一阶段验证，但最终结果仍需等待独立机构复核后才能确认。";
        Document document = articleDocument("<article><p>" + FIRST_PARAGRAPH + "</p><p>" + companyStatement
                + "</p><p>" + sourceSentence + "</p><p>" + SECOND_PARAGRAPH + "</p></article>");

        String content = service.extractContent(document, "https://example.test/normal-statement", TITLE);

        assertThat(content).contains(companyStatement, sourceSentence, FIRST_PARAGRAPH, SECOND_PARAGRAPH);
    }

    @Test
    void boilerplateInMiddleIsRemovedWithoutCuttingFollowingArticleParagraphs() {
        String middleNoise = "本平台所发布内容仅供信息参考，转载使用需获得授权，相关版权责任由使用者承担。";
        Document document = articleDocument("<article><p>" + FIRST_PARAGRAPH + "</p><p>" + SECOND_PARAGRAPH
                + "</p><p>" + middleNoise + "</p><p>" + THIRD_PARAGRAPH + "</p></article>");

        String content = service.extractContent(document, "https://example.test/middle-noise", TITLE);

        assertThat(content).contains(FIRST_PARAGRAPH, SECOND_PARAGRAPH, THIRD_PARAGRAPH)
                .doesNotContain(middleNoise);
    }

    @Test
    void largeFeedParentDoesNotBeatSmallCompleteArticleContainer() {
        Document document = Jsoup.parse("""
                <html><body><main class='feed-content'>
                  <section class='story-body'><h1>%s</h1><p>%s</p><p>%s</p></section>
                  <section class='archive-block'><h2>行业新闻发布新报告</h2><p>%s</p></section>
                  <section class='archive-block'><h2>市场数据出现新变化</h2><p>%s</p></section>
                  <section class='archive-block'><h2>企业宣布新的合作计划</h2><p>%s</p></section>
                </main></body></html>
                """.formatted(TITLE, FIRST_PARAGRAPH, SECOND_PARAGRAPH,
                OTHER_PARAGRAPH, OTHER_PARAGRAPH, OTHER_PARAGRAPH));

        String content = service.extractContent(document, "https://example.test/feed-parent", TITLE);

        assertFullArticle(content);
        assertThat(content).doesNotContain("行业新闻发布新报告", OTHER_PARAGRAPH);
    }

    @Test
    void titleSimilarityHandlesSiteSuffixAndPunctuationDifferences() {
        Document document = Jsoup.parse("<html><body><div class='page'><h1>" + TITLE
                + "｜示例资讯网站</h1><section class='story-body'><p>" + FIRST_PARAGRAPH
                + "</p><p>" + SECOND_PARAGRAPH + "</p></section></div></body></html>");

        assertFullArticle(service.extractContent(document, "https://example.test/title-suffix", TITLE));
    }

    @Test
    void oldCleanVersionIsLazyRepairedAndUpgraded() {
        Document cleanPage = articleDocument("<article><p>" + FIRST_PARAGRAPH
                + "</p><p>" + SECOND_PARAGRAPH + "</p></article>");
        StubArticleContentService stub = new StubArticleContentService(cleanPage);
        ArticleCache old = remoteArticle("摘要", FIRST_PARAGRAPH + "\n\n" + SECOND_PARAGRAPH
                + "\n\n旧版缓存中的平台声明和推荐内容。", "SCRAPED_CLEAN_V7");

        ArticleContentService.ContentResult result = stub.resolve(old);

        assertThat(stub.fetchCount).isEqualTo(1);
        assertThat(result.source()).isEqualTo(ArticleContentService.CLEAN_CONTENT_SOURCE);
        assertFullArticle(result.content());
        assertThat(result.content()).doesNotContain("旧版缓存");
    }

    @Test
    void currentVersionCacheMustStillPassSingleArticleConsistencyValidation() {
        String contaminated = FIRST_PARAGRAPH + "\n\n" + SECOND_PARAGRAPH + "\n\n" + OTHER_TITLE
                + "\n\n2026年8月18日 来源：公开信息\n\n" + OTHER_PARAGRAPH + "\n\n" + OTHER_PARAGRAPH;

        assertThat(service.isReusableFullContent(contaminated, ArticleContentService.CLEAN_CONTENT_SOURCE,
                TITLE, "简短摘要")).isFalse();
    }

    @Test
    void regressionFixtureStopsAtPlainDivArticleTitleAndExposesTrace() throws IOException {
        Document document = loadFixture("/fixtures/multi-article-div-boundary.html");

        ArticleContentService.ArticleExtractionDebugResult trace = service.debugExtraction(document,
                "https://example.test/regression/div-title", TITLE, "简短摘要");
        String content = service.extractContent(document, "https://example.test/regression/div-title", TITLE);

        assertFullArticle(content);
        assertThat(content).doesNotContain(OTHER_TITLE, OTHER_PARAGRAPH, "本平台", "Notice:");
        assertThat(trace.titleAnchorTag()).isEqualTo("div");
        assertThat(trace.selectedRootTag()).isEqualTo("div");
        assertThat(trace.selectedRootClass()).contains("content-stream");
        assertThat(trace.boundaryReason()).isEqualTo("NEW_TITLE_SIGNAL+NEW_CONTENT_BLOCK_SIGNAL");
        assertThat(trace.blocks()).anySatisfy(block -> {
            assertThat(block.tag()).isEqualTo("div");
            assertThat(block.paragraphType()).isEqualTo("NEW_ARTICLE_TITLE");
            assertThat(block.kept()).isFalse();
        });
        assertThat(trace.candidates()).isNotEmpty()
                .anySatisfy(candidate -> assertThat(candidate.rejectionReason()).isEqualTo("ACCEPTED"));
    }

    @Test
    void structuredArticleBodyUsesTheSameSegmentationAndStopsAtShareControls() throws IOException {
        Document document = loadFixture("/fixtures/structured-article-with-share-and-news-stream.html");
        String contaminated = FIRST_PARAGRAPH + "\n\n" + SECOND_PARAGRAPH
                + "\n\n用微信扫码二维码\n\n分享至好友和朋友圈\n\n" + OTHER_TITLE + "\n\n" + OTHER_PARAGRAPH;
        StubArticleContentService stub = new StubArticleContentService(document);
        ArticleCache old = remoteArticle("简短摘要", contaminated, "STRUCTURED_ARTICLE_BODY_V4");

        ArticleContentService.ArticleExtractionDebugResult trace = service.debugExtraction(document,
                "https://example.test/regression/structured-stream", TITLE, "简短摘要");
        ArticleContentService.ContentResult result = stub.resolve(old);

        assertThat(stub.fetchCount).isEqualTo(1);
        assertThat(result.source()).isEqualTo(ArticleContentService.STRUCTURED_CONTENT_SOURCE);
        assertFullArticle(result.content());
        assertThat(result.content()).doesNotContain("扫码二维码", "分享至好友", "淘宝闪购", "黑神话");
        assertThat(trace.selectedRootTag()).isEqualTo("script");
        assertThat(trace.boundaryReason()).isEqualTo("SHARE_CONTROL_SEQUENCE_BOUNDARY");
        assertThat(trace.blocks()).anySatisfy(block -> {
            assertThat(block.paragraphType()).isEqualTo("NAVIGATION");
            assertThat(block.reason()).isEqualTo("SHARE_CONTROL_SEQUENCE_BOUNDARY");
        });
    }

    @Test
    void domArticleStopsAtShareControlsEvenWhenManyNewsParagraphsFollow() {
        String otherOne = "淘宝闪购旗下到家餐饮项目已在上海和杭州启动新一轮测试，并与多家餐饮品牌展开合作。";
        String otherTwo = "该项目面向家庭宴请和商务宴请场景，需要提前预约下单并由合作餐厅完成配送。";
        Document document = articleDocument("<article><p>" + FIRST_PARAGRAPH + "</p><p>" + SECOND_PARAGRAPH
                + "</p><p>用微信扫码二维码</p><p>分享至好友和朋友圈</p><p>淘宝闪购在上海、杭州内测到家餐饮项目</p><p>"
                + otherOne + "</p><p>" + otherTwo + "</p></article>");

        ArticleContentService.ArticleExtractionDebugResult trace = service.debugExtraction(document,
                "https://example.test/regression/dom-share-stream", TITLE, "简短摘要");
        String content = service.extractContent(document, "https://example.test/regression/dom-share-stream", TITLE);

        assertFullArticle(content);
        assertThat(content).doesNotContain("扫码二维码", "分享至好友", "淘宝闪购", otherOne, otherTwo);
        assertThat(trace.boundaryReason()).isEqualTo("SHARE_CONTROL_SEQUENCE_BOUNDARY");
    }

    @Test
    void leadingShareControlsAndSourceCreditAreFilteredBeforeArticleBody() {
        String sourceCredit = "本文来源：时代财经";
        Document document = articleDocument("<article><p>用微信扫码二维码</p><p>分享至好友和朋友圈</p><p>"
                + sourceCredit + "</p><p>" + FIRST_PARAGRAPH + "</p><p>" + SECOND_PARAGRAPH
                + "</p><p>" + THIRD_PARAGRAPH + "</p></article>");

        ArticleContentService.ArticleExtractionDebugResult trace = service.debugExtraction(document,
                "https://example.test/regression/leading-share", TITLE, "简短摘要");
        String content = service.extractContent(document, "https://example.test/regression/leading-share", TITLE);

        assertThat(content).contains(FIRST_PARAGRAPH, SECOND_PARAGRAPH, THIRD_PARAGRAPH)
                .doesNotContain("扫码二维码", "分享至好友", sourceCredit);
        assertThat(trace.blocks()).anySatisfy(block -> {
            assertThat(block.preview()).contains("扫码二维码");
            assertThat(block.paragraphType()).isEqualTo("NAVIGATION");
            assertThat(block.kept()).isFalse();
        }).anySatisfy(block -> {
            assertThat(block.preview()).contains(sourceCredit);
            assertThat(block.paragraphType()).isEqualTo("SOURCE_INFO");
            assertThat(block.kept()).isFalse();
        });
    }

    @Test
    void parenthesizedMultiPublisherAttributionIsRemovedAtTail() {
        String aggregation = "（时代财经记者综合自证券时报、中国新闻网、广州日报、每日经济新闻、科创板日报等）";
        String validParenthetical = "（公司表示该计划不影响现有人员收入，并将在全国继续推进。）";
        Document document = articleDocument("<article><p>" + FIRST_PARAGRAPH + "</p><p>"
                + validParenthetical + "</p><p>" + SECOND_PARAGRAPH + "</p><p>" + THIRD_PARAGRAPH
                + "</p><p>" + aggregation + "</p></article>");

        String content = service.extractContent(document, "https://example.test/regression/source-list-tail", TITLE);

        assertThat(content).contains(FIRST_PARAGRAPH, validParenthetical, SECOND_PARAGRAPH, THIRD_PARAGRAPH)
                .doesNotContain(aggregation);
    }

    @Test
    void structuredBodyFiltersLeadingShareSourceAndTrailingPublisherList() throws IOException {
        Document document = loadFixture("/fixtures/structured-article-with-leading-share-and-source-tail.html");

        ArticleContentService.ArticleExtractionDebugResult trace = service.debugExtraction(document,
                "https://example.test/regression/structured-leading-share", TITLE, "简短摘要");
        String content = service.extractContent(document,
                "https://example.test/regression/structured-leading-share", TITLE);

        assertThat(content).contains(FIRST_PARAGRAPH, SECOND_PARAGRAPH, THIRD_PARAGRAPH)
                .doesNotContain("扫码二维码", "分享至好友", "本文来源", "综合自证券时报");
        assertThat(trace.selectedRootTag()).isEqualTo("script");
        assertThat(trace.boundaryReason()).isEqualTo("TAIL_NOISE_SEQUENCE");
    }

    @Test
    void plainParagraphTitleStartsNewTopicWithoutHeadingTagOrShareControls() {
        String nextTitle = "淘宝闪购在上海、杭州内测到家餐饮项目";
        String otherOne = "淘宝闪购旗下家宴服务已在上海和杭州进入测试阶段，多家高端餐厅加入新的到家餐饮计划。";
        String otherTwo = "淘宝闪购将为家宴订单提供预约制作、专属包装和恒温配送，并继续评估餐饮项目的覆盖范围。";
        Document document = articleDocument("<article><p>" + FIRST_PARAGRAPH + "</p><p>" + SECOND_PARAGRAPH
                + "</p><p>" + nextTitle + "</p><p>" + otherOne + "</p><p>" + otherTwo + "</p></article>");

        ArticleContentService.ArticleExtractionDebugResult trace = service.debugExtraction(document,
                "https://example.test/regression/plain-title", TITLE, "简短摘要");
        String content = service.extractContent(document, "https://example.test/regression/plain-title", TITLE);

        assertFullArticle(content);
        assertThat(content).doesNotContain(nextTitle, otherOne, otherTwo);
        assertThat(trace.boundaryReason()).isEqualTo("TEXTUAL_TITLE_SIGNAL+TOPIC_RESET_SIGNAL");
    }

    @Test
    void structureSegmentationStopsParallelContentGroupWithoutSecondTitle() {
        String otherOne = "深海考古队在远洋海沟完成新一轮机器人潜航，声呐图像记录了沉船遗址、陶瓷分布和海底地形，研究人员将据此制定文物保护方案。";
        String otherTwo = "后续航次将使用水下机械臂采集少量样本，并围绕船体年代和古代航线开展实验分析，这是一组与当前新闻事件完全独立的内容。";
        Document document = Jsoup.parse("""
                <html><body><main class='aggregated-content'>
                  <div itemprop='headline'>%s</div>
                  <div class='stream'>
                    <div><p>%s</p><p>%s</p></div>
                    <div><p>%s</p><p>%s</p></div>
                  </div>
                </main></body></html>
                """.formatted(TITLE, FIRST_PARAGRAPH, SECOND_PARAGRAPH, otherOne, otherTwo));

        ArticleContentService.ArticleExtractionDebugResult trace = service.debugExtraction(document,
                "https://example.test/regression/no-second-title", TITLE, "简短摘要");

        assertThat(service.extractContent(document, "https://example.test/regression/no-second-title", TITLE))
                .contains(FIRST_PARAGRAPH, SECOND_PARAGRAPH)
                .doesNotContain(otherOne, otherTwo);
        assertThat(trace.boundaryReason()).isEqualTo("STRUCTURE_RESET_SIGNAL+TOPIC_RESET_SIGNAL");
        assertThat(trace.blocks()).anySatisfy(block -> {
            assertThat(block.paragraphType()).isEqualTo("NEW_ARTICLE_TITLE");
            assertThat(block.reason()).isEqualTo("STRUCTURE_RESET_SIGNAL+TOPIC_RESET_SIGNAL");
        });
    }

    @Test
    void titleCenteredSelectionChoosesMinimalCompleteFollowingSibling() {
        String otherOne = "火星探测器完成轨道调整并传回新的地貌影像，科研团队正在分析陨石坑分布和地下冰层线索，为后续着陆任务选择安全区域。";
        String otherTwo = "地面测控中心还将安排多轮通信校验，新的观测数据会用于修正飞行参数，这组航天任务记录与当前新闻事件没有共同主体。";
        Document document = articleDocument("<div class='current-unit'><p>" + FIRST_PARAGRAPH
                + "</p><p>" + SECOND_PARAGRAPH + "</p></div><div class='other-unit'><p>"
                + otherOne + "</p><p>" + otherTwo + "</p></div>");

        ArticleContentService.ArticleExtractionDebugResult trace = service.debugExtraction(document,
                "https://example.test/regression/sibling-stream", TITLE, "简短摘要");

        String content = service.extractContent(document, "https://example.test/regression/sibling-stream", TITLE);
        assertFullArticle(content);
        assertThat(content).doesNotContain(otherOne, otherTwo);
        assertThat(trace.selectedRootClass()).contains("current-unit");
        assertThat(trace.boundaryReason()).isEqualTo("END_OF_ROOT");
    }

    private Document articleDocument(String content) {
        return Jsoup.parse("<html><body><h1>" + TITLE + "</h1>" + content + "</body></html>");
    }

    private Document loadFixture(String path) throws IOException {
        try (InputStream input = Objects.requireNonNull(getClass().getResourceAsStream(path))) {
            return Jsoup.parse(input, "UTF-8", "https://example.test/fixture");
        }
    }

    private ArticleCache remoteArticle(String description, String content, String source) {
        return new ArticleCache(TITLE, description, content, "科技", "测试",
                "https://example.test/news/1", "测试来源", LocalDateTime.now(), source);
    }

    private void assertFullArticle(String content) {
        assertThat(content).contains(FIRST_PARAGRAPH, SECOND_PARAGRAPH).contains("\n\n");
    }

    private static final class StubArticleContentService extends ArticleContentService {
        private final Document document;
        private int fetchCount;

        private StubArticleContentService(Document document) {
            super(new ObjectMapper());
            this.document = document;
        }

        @Override
        protected Document fetchDocument(String url) throws IOException {
            fetchCount++;
            return document.clone();
        }
    }
}
