export type ApiMessageSender = 'CLIENT' | 'ADVISOR';
export type ApiDeliveryStatus = 'PENDING' | 'SENT' | 'DELIVERED' | 'FAILED' | 'READ';
export type ApiConversationChannel = 'BOT' | 'BUSINESS';

export interface ClientSummaryResponse {
  id: string;
  name: string;
  telegramChatId: number;
  unreadCount: number;
  lastMessageAt: string | null;
  channel: ApiConversationChannel;
  canReply: boolean;
  origin: string | null;
  contactPhone: string | null;
}

export interface MediaResponse {
  id: string;
  kind: 'PHOTO' | 'DOCUMENT' | 'AUDIO';
  fileName: string;
  mimeType: string;
  sizeBytes: number;
  url: string;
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
  deletedAt: string | null;
  media: MediaResponse | null;
}

export interface BusinessConnectionResponse {
  businessConnectionId: string;
  username: string | null;
  enabled: boolean;
  canReply: boolean;
  canReadMessages: boolean;
  updatedAt: string;
}
