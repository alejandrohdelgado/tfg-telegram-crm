import { TestBed } from '@angular/core/testing';
import { ChatMessage } from './conversation';
import { ConversationStore } from './conversation-store';

describe('ConversationStore', () => {
  it('exposes the conversation selected by the advisor', () => {
    const store = TestBed.inject(ConversationStore);

    store.selectConversation('client-002');

    expect(store.selectedConversationId()).toBe('client-002');
    expect(store.selectedConversation()?.id).toBe('client-002');
  });

  it('publishes an incoming message in the active conversation', () => {
    const store = TestBed.inject(ConversationStore);
    store.selectConversation('client-001');
    const message: ChatMessage = {
      id: 'message-live',
      text: 'Nuevo mensaje sintético',
      sender: 'client',
    };

    store.receiveIncomingMessage('client-001', message);

    expect(store.selectedConversation()?.messages).toContain(message);
    expect(store.selectedConversation()?.hasUnreadMessages).toBe(false);
  });
});
