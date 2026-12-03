import { computed, Injectable, signal } from '@angular/core';
import { ChatMessage } from './conversation';
import { MOCK_CONVERSATIONS } from './mock-conversations';
import {
  ConversationPanelState,
  hasUnreadConversations as containsUnread,
  receiveIncomingMessage as applyIncomingMessage,
  selectConversation as selectConversationState,
  sendAdvisorMessage as applyAdvisorMessage,
} from './conversation-state';

@Injectable({ providedIn: 'root' })
export class ConversationStore {
  private readonly state = signal<ConversationPanelState>({
    selectedConversationId: null,
    conversations: MOCK_CONVERSATIONS,
  });

  readonly conversations = computed(() => this.state().conversations);
  readonly selectedConversationId = computed(
    () => this.state().selectedConversationId,
  );
  readonly selectedConversation = computed(() => {
    const id = this.selectedConversationId();
    return this.conversations().find((conversation) => conversation.id === id) ?? null;
  });
  readonly hasUnreadConversations = computed(
    () => containsUnread(this.conversations()),
  );

  selectConversation(id: string): void {
    this.state.update((current) => selectConversationState(current, id));
  }

  receiveIncomingMessage(conversationId: string, message: ChatMessage): void {
    this.state.update((current) =>
      applyIncomingMessage(current, conversationId, message),
    );
  }

  sendAdvisorMessage(text: string): void {
    this.state.update((current) =>
      applyAdvisorMessage(current, `advisor-${crypto.randomUUID()}`, text),
    );
  }
}
