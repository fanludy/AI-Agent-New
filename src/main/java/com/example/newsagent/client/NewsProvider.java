package com.example.newsagent.client;

import com.example.newsagent.dto.NewsItemDto;

import java.util.List;

public interface NewsProvider {
    List<NewsItemDto> search(String keyword, int limit);

    default List<NewsItemDto> search(String keyword, int limit, int page, boolean randomize) {
        return search(keyword, limit);
    }
}
