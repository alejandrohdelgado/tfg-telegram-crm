import { ChatMessage, ClientConversation } from './conversation';
import {
  ConversationPanelState,
  hasUnreadConversations,
  markConversationAsRead,
  receiveIncomingMessage,
  selectConversation,
  sendAdvisorMessage,
} from './conversation-state';

describe('hasUnreadConversations', () => {
  it('returns false when there are no conversations', () => {
    expect(hasUnreadConversations([])).toBe(false);
  });

  it('returns true when at least one conversation is unread', () => {
    expect(
      hasUnreadConversations([{ hasUnreadMessages: true }]),
    ).toBe(true);
  });

  it('returns false when every conversation is read', () => {
    expect(
      hasUnreadConversations([{ hasUnreadMessages: false }]),
    ).toBe(false);
  });

});

describe('markConversationAsRead', () => {
  it('marks only the selected conversation as read', () => {
    const conversations: ClientConversation[] = [
      { id: 'client-001', clientName: 'Cliente 1', messages: [], hasUnreadMessages: true },
      { id: 'client-002', clientName: 'Cliente 2', messages: [], hasUnreadMessages: true },
    ];

    const result = markConversationAsRead(conversations, 'client-001');

    expect(result[0].hasUnreadMessages).toBe(false);
    expect(result[1].hasUnreadMessages).toBe(true);
    expect(conversations[0].hasUnreadMessages).toBe(true);
  });
});

describe('selectConversation', () => {
  it('selects one conversation and marks only it as read', () => {
    const initialState = {
      selectedConversationId: null as string | null,
      conversations: [
        { id: 'client-001', clientName: 'Cliente 1', messages: [], hasUnreadMessages: true },
        { id: 'client-002', clientName: 'Cliente 2', messages: [], hasUnreadMessages: true },
      ],
    };

    const result = selectConversation(initialState, 'client-001');

    expect(result.selectedConversationId).toBe('client-001');
    expect(result.conversations[0].hasUnreadMessages).toBe(false);
    expect(result.conversations[1].hasUnreadMessages).toBe(true);
    expect(initialState.conversations[0].hasUnreadMessages).toBe(true);
  });
});

describe('sendAdvisorMessage', () => {
  const createState = (selectedConversationId: string | null = 'client-001'): ConversationPanelState => ({
    selectedConversationId,
    conversations: [
      { id: 'client-001', clientName: 'Cliente 1', messages: [], hasUnreadMessages: false },
      { id: 'client-002', clientName: 'Cliente 2', messages: [], hasUnreadMessages: true },
    ],
  });

  it('adds a trimmed advisor message only to the selected conversation', () => {
    const initialState = createState();

    const result = sendAdvisorMessage(
      initialState,
      'advisor-message-001',
      '  Respuesta de prueba\nsegunda línea  ',
    );

    expect(result.conversations[0].messages).toEqual([
      { id: 'advisor-message-001', text: 'Respuesta de prueba\nsegunda línea', sender: 'advisor' },
    ]);
    expect(result.conversations[0].hasUnreadMessages).toBe(false);
    expect(result.conversations[1]).toEqual(initialState.conversations[1]);
    expect(initialState.conversations[0].messages).toEqual([]);
  });

  it('does not add an empty or whitespace-only message', () => {
    const initialState = createState();

    expect(sendAdvisorMessage(initialState, 'advisor-message-002', ' \n  ')).toBe(initialState);
  });

  it('does not add a message when there is no selected conversation', () => {
    const initialState = createState(null);

    expect(sendAdvisorMessage(initialState, 'advisor-message-003', 'Respuesta')).toBe(initialState);
  });
});

describe('receiveIncomingMessage', () => {
  const createState = (): ConversationPanelState => ({
    selectedConversationId: 'client-001',
    conversations: [
      { id: 'client-001', clientName: 'Cliente 1', messages: [], hasUnreadMessages: false },
      { id: 'client-002', clientName: 'Cliente 2', messages: [], hasUnreadMessages: false },
    ],
  });
  const message: ChatMessage = {
    id: 'message-new',
    text: 'Mensaje de prueba',
    sender: 'client',
  };

  it('marks an inactive conversation as unread', () => {
    const result = receiveIncomingMessage(createState(), 'client-002', message);
    expect(result.conversations[1].messages).toEqual([message]);
    expect(result.conversations[1].hasUnreadMessages).toBe(true);
  });

  it('shows a message in the active conversation without marking it unread', () => {
    const result = receiveIncomingMessage(createState(), 'client-001', message);
    expect(result.conversations[0].messages).toEqual([message]);
    expect(result.conversations[0].hasUnreadMessages).toBe(false);
  });
});
