package edu.csu.campusloop.controller;

import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.ChatBlockDto;
import edu.csu.campusloop.dto.ChatOpenDto;
import edu.csu.campusloop.dto.ChatReadDto;
import edu.csu.campusloop.dto.ChatSendDto;
import edu.csu.campusloop.query.ChatListQuery;
import edu.csu.campusloop.query.ChatMessageQuery;
import edu.csu.campusloop.service.ChatService;
import edu.csu.campusloop.vo.ChatMessageView;
import edu.csu.campusloop.vo.ChatMessages;
import edu.csu.campusloop.vo.ChatSummary;
import edu.csu.campusloop.vo.ChatView;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/chat")
public class ChatController {
    private final ChatService chat;

    public ChatController(ChatService chat) {
        this.chat = chat;
    }

    /** API-095：按上下文获取或创建匿名会话。 */
    @PostMapping("/open")
    public Result<ChatView> open(@Valid @RequestBody ChatOpenDto input) {
        return chat.open(input);
    }

    /** API-096：仅本人参与的匿名会话分页。 */
    @GetMapping("/list")
    public Result<Page<ChatSummary>> list(@Valid ChatListQuery query) {
        return chat.list(query);
    }

    /** API-097：按消息 ID 游标读取会话内正常消息。 */
    @GetMapping("/messages")
    public Result<ChatMessages> messages(@Valid ChatMessageQuery query) {
        return chat.messages(query);
    }

    /** API-098：发送纯文字私聊消息。 */
    @PostMapping("/send")
    public Result<ChatMessageView> send(@Valid @RequestBody ChatSendDto input) {
        return chat.send(input);
    }

    /** API-099：向前推进本人已读位置。 */
    @PostMapping("/read")
    public Result<Boolean> read(@Valid @RequestBody ChatReadDto input) {
        return chat.markRead(input);
    }

    /** API-100：屏蔽或解除屏蔽。 */
    @PostMapping("/block")
    public Result<Boolean> block(@Valid @RequestBody ChatBlockDto input) {
        return chat.block(input);
    }
}
