export type MessageSender = 'client' | 'advisor';

export type ConversationChannel = 'BOT' | 'BUSINESS';

export type DeliveryStatus = 'PENDING' | 'SENT' | 'DELIVERED' | 'FAILED' | 'READ';

export interface PanelClient {
  id: string;
  name: string;
  unreadCount: number;
  lastMessageAt: string | null;
  channel: ConversationChannel;
  canReply: boolean;
  origin: string | null;
  contactPhone: string | null;
}

export interface PanelMessage {
  id: string;
  clientId: string;
  text: string;
  sender: MessageSender;
  deliveryStatus: DeliveryStatus;
  readByAdvisor: boolean;
  createdAt: string;
  deletedAt: string | null;
}
