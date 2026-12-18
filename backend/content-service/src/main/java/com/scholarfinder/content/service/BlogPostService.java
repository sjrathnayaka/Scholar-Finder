package com.scholarfinder.content.service;

import com.scholarfinder.content.support.TextSanitizer;
import com.scholarfinder.content.dto.BlogPostDto;
import com.scholarfinder.content.dto.BlogPostRequest;
import com.scholarfinder.content.dto.CategoryDto;
import com.scholarfinder.content.dto.PagedResponse;
import com.scholarfinder.content.dto.TagDto;
import com.scholarfinder.content.entity.BlogPost;
import com.scholarfinder.content.entity.Category;
import com.scholarfinder.content.entity.Tag;
import com.scholarfinder.content.repository.BlogPostRepository;
import com.scholarfinder.content.repository.CategoryRepository;
import com.scholarfinder.content.repository.TagRepository;
import jakarta.persistence.EntityNotFoundException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Transactional
public class BlogPostService {

    private final BlogPostRepository blogPostRepository;
    private final CategoryRepository categoryRepository;
    private final TagRepository tagRepository;

    public BlogPostService(BlogPostRepository blogPostRepository,
                           CategoryRepository categoryRepository,
                           TagRepository tagRepository) {
        this.blogPostRepository = blogPostRepository;
        this.categoryRepository = categoryRepository;
        this.tagRepository = tagRepository;
    }

    /**
     * Create a new blog post.
     */
    public BlogPostDto createBlogPost(BlogPostRequest request, Long authorId) {
        BlogPost blogPost = new BlogPost();
        mapRequestToEntity(request, blogPost);
        blogPost.setAuthorId(authorId);
        blogPost.setSlug(generateSlug(request.getTitle()));
        blogPost.setStatus(Boolean.TRUE.equals(request.getPublish()) ? "PUBLISHED" : "DRAFT");
        if ("PUBLISHED".equals(blogPost.getStatus())) {
            blogPost.setPublishedAt(LocalDateTime.now());
        }
        blogPost.setViewsCount(0);
        blogPost.setLikesCount(0);
        blogPost.setCommentsCount(0);
        
        BlogPost saved = blogPostRepository.save(blogPost);
        
        // Increment tag usage counts
        if (blogPost.getTags() != null) {
            blogPost.getTags().forEach(tag -> tagRepository.incrementUsageCount(tag.getId()));
        }
        
        return mapToDto(saved);
    }

    /**
     * Update an existing blog post.
     */
    public BlogPostDto updateBlogPost(Long id, BlogPostRequest request) {
        Long blogPostId = requireId(id, "Blog post");
        BlogPost blogPost = blogPostRepository.findById(blogPostId)
            .orElseThrow(() -> new EntityNotFoundException("Blog post not found with id: " + id));
        
        // Track old tags to update usage counts
        Set<Tag> oldTags = new HashSet<>(blogPost.getTags() != null ? blogPost.getTags() : new HashSet<>());
        
        mapRequestToEntity(request, blogPost);
        BlogPost saved = blogPostRepository.save(blogPost);
        
        // Update tag usage counts
        if (request.getTagIds() != null) {
            Set<Tag> newTags = new HashSet<>(tagRepository.findAllByIdIn(request.getTagIds()));
            
            // Decrement count for removed tags
            oldTags.stream()
                .filter(tag -> !newTags.contains(tag))
                .forEach(tag -> tagRepository.decrementUsageCount(tag.getId()));
            
            // Increment count for new tags
            newTags.stream()
                .filter(tag -> !oldTags.contains(tag))
                .forEach(tag -> tagRepository.incrementUsageCount(tag.getId()));
        }
        
        return mapToDto(saved);
    }

    /**
     * Get blog post by ID.
     */
    @Transactional(readOnly = true)
    public BlogPostDto getBlogPostById(Long id) {
        Long blogPostId = requireId(id, "Blog post");
        BlogPost blogPost = blogPostRepository.findById(blogPostId)
            .orElseThrow(() -> new EntityNotFoundException("Blog post not found with id: " + id));
        return mapToDto(blogPost);
    }

    /**
     * Get blog post by slug and increment view count.
     */
    public BlogPostDto getBlogPostBySlug(String slug) {
        BlogPost blogPost = blogPostRepository.findBySlug(slug)
            .orElseThrow(() -> new EntityNotFoundException("Blog post not found with slug: " + slug));
        blogPostRepository.incrementViewCount(blogPost.getId());
        return mapToDto(blogPost);
    }

    /**
     * Get published blog posts with pagination.
     */
    @Transactional(readOnly = true)
    public PagedResponse<BlogPostDto> getPublishedBlogPosts(int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        Page<BlogPost> blogPostPage = blogPostRepository.findPublished(pageable);
        return createPagedResponse(blogPostPage);
    }

    /**
     * Get all blog posts with pagination for admin management.
     */
    @Transactional(readOnly = true)
    public PagedResponse<BlogPostDto> getAllBlogPostsForAdmin(int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        Page<BlogPost> blogPostPage = blogPostRepository.findAllForAdmin(pageable);
        return createPagedResponse(blogPostPage);
    }

    /**
     * Get featured blog posts.
     */
    @Transactional(readOnly = true)
    public List<BlogPostDto> getFeaturedBlogPosts(int limit) {
        return blogPostRepository.findFeatured(PageRequest.of(0, limit))
            .stream()
            .map(this::mapToDto)
            .collect(Collectors.toList());
    }

    /**
     * Get popular blog posts.
     */
    @Transactional(readOnly = true)
    public List<BlogPostDto> getPopularBlogPosts(int limit) {
        return blogPostRepository.findPopular(PageRequest.of(0, limit))
            .stream()
            .map(this::mapToDto)
            .collect(Collectors.toList());
    }

    /**
     * Get blog posts by category.
     */
    @Transactional(readOnly = true)
    public PagedResponse<BlogPostDto> getBlogPostsByCategory(Long categoryId, int page, int size) {
        Long safeCategoryId = requireId(categoryId, "Category");
        Pageable pageable = PageRequest.of(page, size);
        Page<BlogPost> blogPostPage = blogPostRepository.findByCategory(safeCategoryId, pageable);
        return createPagedResponse(blogPostPage);
    }

    /**
     * Get blog posts by tag.
     */
    @Transactional(readOnly = true)
    public PagedResponse<BlogPostDto> getBlogPostsByTag(Long tagId, int page, int size) {
        Long safeTagId = requireId(tagId, "Tag");
        Pageable pageable = PageRequest.of(page, size);
        Page<BlogPost> blogPostPage = blogPostRepository.findByTag(safeTagId, pageable);
        return createPagedResponse(blogPostPage);
    }

    /**
     * Search blog posts.
     */
    @Transactional(readOnly = true)
    public PagedResponse<BlogPostDto> searchBlogPosts(String query, int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        Page<BlogPost> blogPostPage = blogPostRepository.search(query, pageable);
        return createPagedResponse(blogPostPage);
    }

    /**
     * Get recent blog posts.
     */
    @Transactional(readOnly = true)
    public List<BlogPostDto> getRecentBlogPosts(int limit) {
        return blogPostRepository.findRecent(PageRequest.of(0, limit))
            .stream()
            .map(this::mapToDto)
            .collect(Collectors.toList());
    }

    /**
     * Publish a blog post.
     */
    public BlogPostDto publishBlogPost(Long id) {
        Long blogPostId = requireId(id, "Blog post");
        BlogPost blogPost = blogPostRepository.findById(blogPostId)
            .orElseThrow(() -> new EntityNotFoundException("Blog post not found with id: " + id));
        
        if (!"PUBLISHED".equals(blogPost.getStatus()) || blogPost.getPublishedAt() == null) {
            blogPost.setPublishedAt(LocalDateTime.now());
        }
        blogPost.setStatus("PUBLISHED");
        
        BlogPost saved = blogPostRepository.save(blogPost);
        return mapToDto(saved);
    }

    /**
     * Archive a blog post.
     */
    public BlogPostDto archiveBlogPost(Long id) {
        Long blogPostId = requireId(id, "Blog post");
        BlogPost blogPost = blogPostRepository.findById(blogPostId)
            .orElseThrow(() -> new EntityNotFoundException("Blog post not found with id: " + id));
        
        blogPost.setStatus("ARCHIVED");
        
        BlogPost saved = blogPostRepository.save(blogPost);
        return mapToDto(saved);
    }

    /**
     * Move a blog post back to draft status.
     */
    public BlogPostDto draftBlogPost(Long id) {
        Long blogPostId = requireId(id, "Blog post");
        BlogPost blogPost = blogPostRepository.findById(blogPostId)
            .orElseThrow(() -> new EntityNotFoundException("Blog post not found with id: " + id));

        blogPost.setStatus("DRAFT");
        blogPost.setPublishedAt(null);

        BlogPost saved = blogPostRepository.save(blogPost);
        return mapToDto(saved);
    }

    /**
     * Delete a blog post.
     */
    public void deleteBlogPost(Long id) {
        Long blogPostId = requireId(id, "Blog post");
        BlogPost blogPost = blogPostRepository.findById(blogPostId)
            .orElseThrow(() -> new EntityNotFoundException("Blog post not found with id: " + id));
        
        // Decrement tag usage counts
        if (blogPost.getTags() != null) {
            blogPost.getTags().forEach(tag -> tagRepository.decrementUsageCount(tag.getId()));
        }
        
        blogPostRepository.deleteById(blogPostId);
    }

    /**
     * Set blog post as featured.
     */
    public BlogPostDto setFeatured(Long id, boolean featured) {
        Long blogPostId = requireId(id, "Blog post");
        BlogPost blogPost = blogPostRepository.findById(blogPostId)
            .orElseThrow(() -> new EntityNotFoundException("Blog post not found with id: " + id));
        
        blogPost.setIsFeatured(featured);
        BlogPost saved = blogPostRepository.save(blogPost);
        return mapToDto(saved);
    }

    /**
     * Like a blog post.
     */
    public void likeBlogPost(Long id) {
        Long blogPostId = requireId(id, "Blog post");
        if (!blogPostRepository.existsById(blogPostId)) {
            throw new EntityNotFoundException("Blog post not found with id: " + id);
        }
        blogPostRepository.incrementLikeCount(blogPostId);
    }

    // Helper methods

    private void mapRequestToEntity(BlogPostRequest request, BlogPost blogPost) {
        // R3 / ISP-03: posts are shown as plain text, so HTML is removed and links must be http(s)
        blogPost.setTitle(TextSanitizer.plain(request.getTitle()));
        blogPost.setExcerpt(TextSanitizer.plain(request.getExcerpt()));
        blogPost.setContent(TextSanitizer.plain(request.getContent()));
        blogPost.setFeaturedImage(TextSanitizer.url(request.getFeaturedImage()));
        blogPost.setImageAlt(TextSanitizer.plain(request.getImageAlt()));
        blogPost.setAuthorName(TextSanitizer.plain(request.getAuthorName()));
        blogPost.setAuthorBio(TextSanitizer.plain(request.getAuthorBio()));
        blogPost.setAuthorAvatar(TextSanitizer.url(request.getAuthorAvatar()));
        blogPost.setIsFeatured(Boolean.TRUE.equals(request.getIsFeatured()));
        blogPost.setAllowComments(request.getAllowComments() == null ? Boolean.TRUE : request.getAllowComments());
        blogPost.setReadingTime(calculateReadingTime(request.getContent()));
        blogPost.setMetaTitle(TextSanitizer.plain(request.getMetaTitle()));
        blogPost.setMetaDescription(TextSanitizer.plain(request.getMetaDescription()));
        blogPost.setMetaKeywords(TextSanitizer.plain(request.getMetaKeywords()));
        if (request.getRelatedScholarshipIds() != null) {
            blogPost.setRelatedScholarshipIds(request.getRelatedScholarshipIds().toArray(new Long[0]));
        }

        // Set category
        Long categoryId = request.getCategoryId();
        if (categoryId != null) {
            Category category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new EntityNotFoundException("Category not found with id: " + categoryId));
            blogPost.setCategory(category);
        }

        // Set tags
        if (request.getTagIds() != null && !request.getTagIds().isEmpty()) {
            Set<Tag> tags = new HashSet<>(tagRepository.findAllByIdIn(request.getTagIds()));
            blogPost.setTags(tags);
        }
    }

    private BlogPostDto mapToDto(BlogPost blogPost) {
        BlogPostDto dto = new BlogPostDto();
        dto.setId(blogPost.getId());
        dto.setTitle(blogPost.getTitle());
        dto.setSlug(blogPost.getSlug());
        dto.setExcerpt(blogPost.getExcerpt());
        dto.setContent(blogPost.getContent());
        dto.setFeaturedImage(blogPost.getFeaturedImage());
        dto.setImageAlt(blogPost.getImageAlt());
        dto.setAuthorId(blogPost.getAuthorId());
        dto.setAuthorName(blogPost.getAuthorName());
        dto.setAuthorBio(blogPost.getAuthorBio());
        dto.setAuthorAvatar(blogPost.getAuthorAvatar());
        dto.setStatus(blogPost.getStatus());
        dto.setIsFeatured(blogPost.getIsFeatured());
        dto.setAllowComments(blogPost.getAllowComments());
        dto.setViewsCount(blogPost.getViewsCount());
        dto.setLikesCount(blogPost.getLikesCount());
        dto.setCommentsCount(blogPost.getCommentsCount());
        dto.setReadingTime(blogPost.getReadingTime());
        dto.setPublishedAt(blogPost.getPublishedAt());
        dto.setCreatedAt(blogPost.getCreatedAt());
        dto.setUpdatedAt(blogPost.getUpdatedAt());
        dto.setMetaTitle(blogPost.getMetaTitle());
        dto.setMetaDescription(blogPost.getMetaDescription());
        dto.setMetaKeywords(blogPost.getMetaKeywords());
        if (blogPost.getRelatedScholarshipIds() != null) {
            dto.setRelatedScholarshipIds(Arrays.asList(blogPost.getRelatedScholarshipIds()));
        }

        if (blogPost.getCategory() != null) {
            CategoryDto categoryDto = new CategoryDto();
            categoryDto.setId(blogPost.getCategory().getId());
            categoryDto.setName(blogPost.getCategory().getName());
            categoryDto.setSlug(blogPost.getCategory().getSlug());
            dto.setCategory(categoryDto);
        }

        if (blogPost.getTags() != null) {
            List<TagDto> tagDtos = blogPost.getTags().stream()
                .map(tag -> {
                    TagDto tagDto = new TagDto();
                    tagDto.setId(tag.getId());
                    tagDto.setName(tag.getName());
                    tagDto.setSlug(tag.getSlug());
                    return tagDto;
                })
                .collect(Collectors.toList());
            dto.setTags(tagDtos);
        }

        return dto;
    }

    private PagedResponse<BlogPostDto> createPagedResponse(Page<BlogPost> page) {
        List<BlogPostDto> content = page.getContent().stream()
            .map(this::mapToDto)
            .collect(Collectors.toList());

        return new PagedResponse<>(
            content,
            page.getNumber(),
            page.getSize(),
            page.getTotalElements(),
            page.getTotalPages(),
            page.isFirst(),
            page.isLast(),
            page.hasNext(),
            page.hasPrevious()
        );
    }

    private String generateSlug(String title) {
        String slug = title.toLowerCase()
            .replaceAll("[^a-z0-9\\s-]", "")
            .replaceAll("\\s+", "-")
            .replaceAll("-+", "-")
            .replaceAll("^-|-$", "");

        // Check if slug exists and add suffix if needed
        String originalSlug = slug;
        int counter = 1;
        while (blogPostRepository.existsBySlug(slug)) {
            slug = originalSlug + "-" + counter++;
        }

        return slug;
    }

    private Integer calculateReadingTime(String content) {
        if (content == null || content.isEmpty()) {
            return 1;
        }
        // Average reading speed is about 200 words per minute
        int wordCount = content.split("\\s+").length;
        int readingTime = (int) Math.ceil(wordCount / 200.0);
        return Math.max(1, readingTime);
    }

    private Long requireId(Long id, String label) {
        if (id == null) {
            throw new IllegalArgumentException(label + " id is required");
        }
        return id;
    }
}
