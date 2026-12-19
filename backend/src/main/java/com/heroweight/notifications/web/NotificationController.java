package com.heroweight.notifications.web;

import com.heroweight.identity.CurrentUser;
import com.heroweight.notifications.inbox.Inbox;
import com.heroweight.notifications.push.PushDevices;
import com.heroweight.notifications.web.NotificationDtos.DeviceRequest;
import com.heroweight.notifications.web.NotificationDtos.PageResponse;
import com.heroweight.notifications.web.NotificationDtos.ReadRequest;
import com.heroweight.notifications.web.NotificationDtos.SettingsBody;
import com.heroweight.notifications.web.NotificationDtos.UnreadResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** What the player was told, which of it is pushed, and the phones it is pushed to. */
@RestController
@RequestMapping("/api/v1/notifications")
@Tag(name = "notifications")
@SecurityRequirement(name = "accessToken")
class NotificationController {

    private final Inbox inbox;
    private final PushDevices devices;

    NotificationController(Inbox inbox, PushDevices devices) {
        this.inbox = inbox;
        this.devices = devices;
    }

    @GetMapping
    @Operation(
            operationId = "listNotifications",
            summary = "The player's notifications, the newest first",
            description = "30 at a time. A notification is written a moment after what it is about happened. "
                    + "This list is the record: a push is the same sentence sent to the phone on top.")
    PageResponse list(
            @AuthenticationPrincipal CurrentUser caller,
            @Parameter(description = "The `next` of the stretch before. Left out, the newest ones.")
                    @RequestParam(required = false)
                    UUID before) {
        return PageResponse.of(inbox.list(caller.userId(), before));
    }

    @GetMapping("/unread")
    @Operation(operationId = "countUnreadNotifications", summary = "How many notifications the player has not read")
    UnreadResponse unread(@AuthenticationPrincipal CurrentUser caller) {
        return new UnreadResponse(inbox.unread(caller.userId()));
    }

    @PutMapping("/read")
    @Operation(
            operationId = "markNotificationsRead",
            summary = "Mark notifications as read",
            description = "Everything up to the notification named counts as read from then on.")
    UnreadResponse read(@AuthenticationPrincipal CurrentUser caller, @Valid @RequestBody ReadRequest request) {
        return new UnreadResponse(inbox.markRead(caller.userId(), request.upTo()));
    }

    @GetMapping("/settings")
    @Operation(operationId = "getNotificationSettings", summary = "Which notifications are pushed to the player's phones")
    SettingsBody settings(@AuthenticationPrincipal CurrentUser caller) {
        return SettingsBody.of(inbox.pushed(caller.userId()));
    }

    @PutMapping("/settings")
    @Operation(
            operationId = "updateNotificationSettings",
            summary = "Choose which notifications are pushed",
            description = "A group that is switched off is still listed in the app; it only stops reaching the phone.")
    SettingsBody update(@AuthenticationPrincipal CurrentUser caller, @Valid @RequestBody SettingsBody request) {
        inbox.setPushed(caller.userId(), request.pushed());
        return settings(caller);
    }

    @PutMapping("/devices/{deviceId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "registerPushDevice",
            summary = "Say which phone pushes go to",
            description = "The phone names itself once (UUIDv7) and sends this whenever the app starts signed "
                    + "in, with the token Expo gave it. The phone then belongs to the player who is signed in "
                    + "on it, for as long as that sign-in lasts. `invalid_push_token` for anything that is "
                    + "not an Expo push token.")
    void register(
            @AuthenticationPrincipal CurrentUser caller,
            @PathVariable UUID deviceId,
            @Valid @RequestBody DeviceRequest request) {
        devices.register(caller.userId(), caller.sessionId(), deviceId, request.token(), request.platform());
    }

    @DeleteMapping("/devices/{deviceId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "removePushDevice",
            summary = "Stop pushing to a phone",
            description = "The app sends this before it signs out. Fine when the phone was not registered.")
    void remove(@AuthenticationPrincipal CurrentUser caller, @PathVariable UUID deviceId) {
        devices.remove(caller.userId(), deviceId);
    }
}
