package com.ats.notification.api.controller;

import com.ats.notification.application.response.UserNotificationResponse;
import com.ats.notification.application.usecase.UserNotificationsUseCase;
import com.ats.shared.security.CurrentUser;
import com.ats.shared.security.access.Permissions;
import com.ats.shared.security.access.RequiresPermission;
import com.ats.shared.web.ApiResponse;
import com.ats.shared.web.BaseController;
import com.ats.shared.web.PageResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** The in-app notifications of the signed-in user. */
@RestController
@RequestMapping("/api/v1/notifications")
@RequiresPermission(Permissions.NOTIFICATION_VIEW)
public class UserNotificationController extends BaseController {

    private static final int MAX_SIZE = 50;

    private final UserNotificationsUseCase useCase;

    public UserNotificationController(UserNotificationsUseCase useCase) {
        this.useCase = useCase;
    }

    @GetMapping
    public ApiResponse<PageResponse<UserNotificationResponse>> list(
            @RequestParam(defaultValue = "false") boolean unreadOnly, @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size, CurrentUser user) {
        return ok(useCase.list(user, unreadOnly, Math.max(1, page), Math.clamp(size, 1, MAX_SIZE)));
    }

    @GetMapping("/unread-count")
    public ApiResponse<Map<String, Long>> unreadCount(CurrentUser user) {
        return ok(Map.of("count", useCase.countUnread(user)));
    }

    @PostMapping("/{id}/read")
    public ApiResponse<Void> markRead(@PathVariable Long id, CurrentUser user) {
        useCase.markRead(id, user);
        return ok(null);
    }

    @PostMapping("/read-all")
    public ApiResponse<Void> markAllRead(CurrentUser user) {
        useCase.markAllRead(user);
        return ok(null);
    }
}
