package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.ReviewSubmitDto;
import edu.csu.campusloop.query.ReviewQuery;
import edu.csu.campusloop.service.ReviewService;
import edu.csu.campusloop.vo.ReviewPublicView;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/review")
public class ReviewController {
    private final ReviewService reviews;

    public ReviewController(ReviewService reviews) {
        this.reviews = reviews;
    }

    /** API-025：提交履约评价；被评价方由服务端按已完成业务推导。 */
    @PostMapping("/submit")
    public Result<ReviewPublicView> submit(@Valid @RequestBody ReviewSubmitDto input) {
        return reviews.submit(input);
    }

    /** API-026：公开评价列表。 */
    @GetMapping("/list")
    public Result<Page<ReviewPublicView>> list(ReviewQuery query) {
        return reviews.list(query);
    }
}
