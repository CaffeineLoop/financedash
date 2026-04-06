package com.finledger.dto.response;

import lombok.Builder;
import lombok.Value;
import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

/**
 * Generic, serialization-friendly wrapper for paginated Spring Data results.
 *
 * <p>Spring's {@link Page} interface serializes fine but carries many fields
 * the client rarely needs. This DTO trims it to the essentials and gives us
 * full control over the JSON shape.
 *
 * @param <T> the type of items in the page
 */
@Value
@Builder
public class PageResponse<T> {

    List<T>  content;
    int      page;
    int      size;
    long     totalElements;
    int      totalPages;
    boolean  last;

    /**
     * Convenience factory that maps a {@link Page} of entities to a
     * {@code PageResponse} of a different type using the provided mapper.
     *
     * @param source the Spring Data page
     * @param mapper entity → DTO conversion function
     * @param <E>    entity type
     * @param <T>    DTO type
     * @return a populated {@link PageResponse}
     */
    public static <E, T> PageResponse<T> from(Page<E> source, Function<E, T> mapper) {
        return PageResponse.<T>builder()
                .content(source.getContent().stream().map(mapper).toList())
                .page(source.getNumber())
                .size(source.getSize())
                .totalElements(source.getTotalElements())
                .totalPages(source.getTotalPages())
                .last(source.isLast())
                .build();
    }
}
