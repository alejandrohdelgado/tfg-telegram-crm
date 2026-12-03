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

  it('adds a local advisor message to the selected conversation with a unique id', () => {
    const store = TestBed.inject(ConversationStore);
    store.selectConversation('client-001');

    store.sendAdvisorMessage('  Respuesta local  ');
    store.sendAdvisorMessage('Otra respuesta');

    const messages = store.selectedConversation()?.messages ?? [];
    const advisorMessages = messages.filter((message) => message.sender === 'advisor');
    expect(advisorMessages.at(-2)?.text).toBe('Respuesta local');
    expect(advisorMessages.at(-1)?.text).toBe('Otra respuesta');
    expect(advisorMessages.at(-2)?.id).toBeTruthy();
    expect(advisorMessages.at(-1)?.id).toBeTruthy();
    expect(advisorMessages.at(-2)?.id).not.toBe(advisorMessages.at(-1)?.id);
    expect(store.selectedConversation()?.hasUnreadMessages).toBe(false);
  });

  it('does not add an empty local advisor message', () => {
    const store = TestBed.inject(ConversationStore);
    store.selectConversation('client-001');
    const messageCount = store.selectedConversation()?.messages.length;

    store.sendAdvisorMessage(' \n  ');

    expect(store.selectedConversation()?.messages.length).toBe(messageCount);
  });

  it('does not add a local advisor message when no conversation is selected', () => {
    const store = TestBed.inject(ConversationStore);

    store.sendAdvisorMessage('Respuesta sin destino');

    expect(store.selectedConversation()).toBeNull();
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
