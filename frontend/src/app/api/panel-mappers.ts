import { ClientSummaryResponse, MessageResponse } from './api-models';
import { MessageSender, PanelClient, PanelMessage } from '../conversation';

const SENDER_BY_API: Record<MessageResponse['sender'], MessageSender> = {
  CLIENT: 'client',
  ADVISOR: 'advisor',
};

export function toPanelClient(response: ClientSummaryResponse): PanelClient {
  return {
    id: response.id,
    name: response.name,
    unreadCount: response.unreadCount,
    lastMessageAt: response.lastMessageAt,
    channel: response.channel,
    canReply: response.canReply,
    origin: response.origin,
    contactPhone: response.contactPhone,
  };
}

function resolveMediaUrl(url: string, apiBaseUrl: string): string {
  if (!apiBaseUrl || !url.startsWith('/')) return url;
  return `${apiBaseUrl.replace(/\/+$/, '')}${url}`;
}

export function toPanelMessage(
  response: MessageResponse,
  apiBaseUrl = '',
): PanelMessage {
  return {
    id: response.id,
    clientId: response.clientId,
    text: response.content,
    sender: SENDER_BY_API[response.sender],
    deliveryStatus: response.deliveryStatus,
    readByAdvisor: response.readByAdvisor,
    createdAt: response.createdAt,
    deletedAt: response.deletedAt,
    media: response.media
      ? {
          ...response.media,
          url: resolveMediaUrl(response.media.url, apiBaseUrl),
        }
      : null,
  };
}
