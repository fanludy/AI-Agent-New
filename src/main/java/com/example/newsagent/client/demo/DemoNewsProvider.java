package com.example.newsagent.client.demo;

import com.example.newsagent.client.NewsProvider;
import com.example.newsagent.dto.NewsItemDto;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;

@Component
@Profile("!real")
public class DemoNewsProvider implements NewsProvider {

    private final List<NewsItemDto> items = List.of(
            news("开源 AI Agent 进入企业工作流", "AI Agent", "科技", "demo://news/ai-agent",
                    "越来越多企业把 AI Agent 接入知识检索、客服与研发流程。新的工程实践强调工具调用、权限边界和可审计轨迹，而不是让模型直接执行不可控动作。团队通常先读取用户或业务上下文，再调用搜索工具获取证据，最后由独立工具产生通知等副作用。\n\n在落地阶段，稳定性来自结构化参数、明确的最大执行步数、失败重试与人工可读的 Trace。Agent 的最终说明应区分事实证据、长期记忆和推断，避免展示模型私有思维链。这种架构既能提升自动化效率，也能让业务人员理解一次推荐为什么发生。"),
            news("国产芯片加速面向端侧智能优化", "芯片", "科技", "demo://news/chip",
                    "端侧人工智能需求推动芯片厂商优化算力、能耗和内存带宽。产业链正围绕推理性能、软硬件协同和开发工具展开竞争，应用重点覆盖手机、汽车与工业设备。"),
            news("规律睡眠成为慢病管理的重要抓手", "睡眠健康", "健康", "demo://news/sleep",
                    "多项健康管理实践把规律睡眠、适量运动与饮食记录结合起来。专家建议成年人保持稳定作息，并根据个体情况评估睡眠质量，不能用单一指标替代专业诊断。"),
            news("利率预期变化影响家庭资产配置", "利率", "财经", "demo://news/rates",
                    "市场对利率路径的预期会影响债券、权益与现金类资产表现。普通投资者更需要关注风险承受能力、分散配置和长期目标，避免因短期波动频繁追涨杀跌。"),
            news("生成式 AI 推动课堂评价方式更新", "AI 教育", "教育", "demo://news/education-ai",
                    "生成式 AI 进入课堂后，教育者开始重新设计作业与评价方式。重点从答案复现转向过程说明、资料核验和真实问题解决，同时需要明确数据隐私与学术诚信边界。"),
            news("绿色能源协同储能提升电网韧性", "储能", "环保", "demo://news/green-energy",
                    "风电和光伏装机增长推动储能与电网调度技术升级。新的示范项目关注全生命周期成本、安全管理与跨区域协同，以提升可再生能源消纳能力并降低碳排放。")
    );

    private static NewsItemDto news(String title, String tag, String category, String url, String content) {
        String description = content.length() > 90 ? content.substring(0, 90) + "…" : content;
        return new NewsItemDto(title, description, content, category, tag, url,
                "Demo News Lab", LocalDateTime.of(2026, 8, 17, 9, 0), "DEMO_FULL_TEXT");
    }

    @Override
    public List<NewsItemDto> search(String keyword, int limit) {
        return search(keyword, limit, 1, false);
    }

    @Override
    public List<NewsItemDto> search(String keyword, int limit, int page, boolean randomize) {
        int safeLimit = Math.max(1, Math.min(limit, 20));
        List<NewsItemDto> matched;
        if (keyword == null || keyword.isBlank() || "全部".equals(keyword) || "热点".equals(keyword)) {
            matched = items;
        } else {
            String needle = keyword.toLowerCase(Locale.ROOT);
            matched = items.stream()
                    .filter(item -> (item.title() + item.description() + item.broadCategory() + item.semanticTag())
                            .toLowerCase(Locale.ROOT).contains(needle))
                    .toList();
        }
        if (matched.isEmpty()) matched = items.stream().limit(1).toList();
        int resultSize = Math.min(safeLimit, matched.size());
        int offset = page <= 1 && !randomize ? 0
                : Math.floorMod(Math.max(1, page) - 1 + (randomize && page <= 1 ? 1 : 0), matched.size());
        List<NewsItemDto> source = matched;
        return IntStream.range(0, resultSize)
                .mapToObj(index -> source.get((offset + index) % source.size()))
                .toList();
    }
}
