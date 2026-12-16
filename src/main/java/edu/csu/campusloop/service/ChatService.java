package edu.csu.campusloop.service;

import edu.csu.campusloop.common.Page;
import edu.csu.campusloop.common.Result;
import edu.csu.campusloop.dto.ChatBlockDto;
import edu.csu.campusloop.dto.ChatOpenDto;
import edu.csu.campusloop.dto.ChatReadDto;
import edu.csu.campusloop.dto.ChatSendDto;
import edu.csu.campusloop.query.ChatListQuery;
import edu.csu.campusloop.query.ChatMessageQuery;
import edu.csu.campusloop.vo.ChatMessageView;
import edu.csu.campusloop.vo.ChatMessages;
import edu.csu.campusloop.vo.ChatSummary;
import edu.csu.campusloop.vo.ChatView;

public interface ChatService {
    Result<ChatView> open(ChatOpenDto input);

    Result<Page<ChatSummary>> list(ChatListQuery query);

    Result<ChatMessages> messages(ChatMessageQuery query);

    Result<ChatMessageView> send(ChatSendDto input);

    Result<Boolean> markRead(ChatReadDto input);

    Result<Boolean> block(ChatBlockDto input);
}
