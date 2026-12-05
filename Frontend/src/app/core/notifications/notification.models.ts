export interface NotificationItem {
  id: number;
  ticketId: number | null;
  type: string;
  message: string;
  read: boolean;
  createdAt: string;
}

export interface UnreadCount {
  unread: number;
}
