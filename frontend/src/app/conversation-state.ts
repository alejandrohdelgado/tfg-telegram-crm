import { ChatMessage, ClientConversation } from './conversation';

export function hasUnreadConversations(
  conversations: readonly Pick<ClientConversation, 'hasUnreadMessages'>[],
): boolean {
  return conversations.some((conversation) => conversation.hasUnreadMessages);
}

export function markConversationAsRead(
  conversations: readonly ClientConversation[],
  conversationId: string,
): ClientConversation[] {
  return conversations.map((conversation) =>
    conversation.id === conversationId
      ? { ...conversation, hasUnreadMessages: false }
      : conversation,
  );
}

export interface ConversationPanelState {
  selectedConversationId: string | null;
  conversations: readonly ClientConversation[];
}

export function selectConversation(
  state: ConversationPanelState,
  conversationId: string,
): ConversationPanelState {
  return {
    ...state,
    selectedConversationId: conversationId,
    conversations: markConversationAsRead(state.conversations, conversationId),
  };
}

export function receiveIncomingMessage(
  state: ConversationPanelState,
  conversationId: string,
  message: ChatMessage,
): ConversationPanelState {
  return {
    ...state,
    conversations: state.conversations.map((conversation) =>
      conversation.id === conversationId
        ? {
            ...conversation,
            messages: [...conversation.messages, message],
            hasUnreadMessages: state.selectedConversationId !== conversationId,
          }
        : conversation,
    ),
  };
}

export function sendAdvisorMessage(
  state: ConversationPanelState,
  messageId: string,
  text: string,
): ConversationPanelState {
  const normalizedText = text.trim();
  const conversationId = state.selectedConversationId;

  if (
    !normalizedText ||
    !conversationId ||
    !state.conversations.some((conversation) => conversation.id === conversationId)
  ) {
    return state;
  }

  const message: ChatMessage = {
    id: messageId,
    text: normalizedText,
    sender: 'advisor',
  };

  return {
    ...state,
    conversations: state.conversations.map((conversation) =>
      conversation.id === conversationId
        ? { ...conversation, messages: [...conversation.messages, message] }
        : conversation,
    ),
  };
}
