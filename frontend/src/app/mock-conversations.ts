import { ClientConversation } from './conversation';

export const MOCK_CONVERSATIONS: readonly ClientConversation[] = [
  {
    id: 'client-001',
    clientName: 'Cliente de prueba 1',
    hasUnreadMessages: false,
    messages: [
      { id: 'message-001', text: 'Hola, tengo una consulta de prueba.', sender: 'client' },
      { id: 'message-002', text: 'Hola. Hemos recibido tu consulta.', sender: 'advisor' },
    ],
  },
  {
    id: 'client-002',
    clientName: 'Cliente de prueba 2',
    hasUnreadMessages: true,
    messages: [
      { id: 'message-003', text: 'Quería consultar el estado de mi trámite.', sender: 'client' },
    ],
  },
];
