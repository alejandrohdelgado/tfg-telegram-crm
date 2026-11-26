export type MessageSender = 'client' | 'advisor';

export interface ChatMessage {
  id: string;
  text: string;
  sender: MessageSender;
}

export interface ClientConversation {
  id: string;
  clientName: string;
  messages: readonly ChatMessage[];
  hasUnreadMessages: boolean;
}
