export type ApiMessageSender = 'CLIENT' | 'ADVISOR';
export type ApiDeliveryStatus = 'PENDING' | 'SENT' | 'DELIVERED' | 'FAILED' | 'READ';

export interface ClientSummaryResponse {
  id: string;
  name: string;
  telegramChatId: number;
  unreadCount: number;
  lastMessageAt: string | null;
}

export interface MessageResponse {
  id: string;
  clientId: string;
  sender: ApiMessageSender;
  content: string;
  deliveryStatus: ApiDeliveryStatus;
  readByAdvisor: boolean;
  readByClient: boolean;
  createdAt: string;
  sentAt: string | null;
  deliveredAt: string | null;
  readAt: string | null;
}
