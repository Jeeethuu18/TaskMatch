import React, { useState, useEffect, useCallback } from 'react';
import PageContainer from '../../components/ui/PageContainer';
import PageHeader from '../../components/ui/PageHeader';
import LoadingState from '../../components/ui/LoadingState';
import ErrorState from '../../components/ui/ErrorState';
import EmptyState from '../../components/ui/EmptyState';
import Button from '../../components/Button';
import NotificationItem from '../../components/notifications/NotificationItem';
import { notificationService } from '../../services/notificationService';
import { handleTabListKeyDown } from '../../utils/tabKeyboard';

/**
 * NotificationsPage Component (Stage 11.8)
 * User notification center providing real-time platform alerts,
 * filtering (all vs unread), pagination, and mark-as-read workflows.
 */
export default function NotificationsPage() {
  const [activeTab, setActiveTab] = useState('all'); // 'all' | 'unread'
  const [notifications, setNotifications] = useState([]);
  const [unreadCount, setUnreadCount] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(null);
  const [markingId, setMarkingId] = useState(null);
  const [isMarkingAll, setIsMarkingAll] = useState(false);

  // Pagination state
  const [page, setPage] = useState(0);
  const [pageSize] = useState(15);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);

  // Fetch unread count independently
  const fetchUnreadCount = useCallback(async () => {
    try {
      const res = await notificationService.getUnreadCount();
      setUnreadCount(res?.unreadCount || 0);
    } catch {
      // Non-critical, ignore
    }
  }, []);

  // Fetch notifications based on active tab and page
  const fetchNotifications = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res =
        activeTab === 'unread'
          ? await notificationService.getUnreadNotifications({ page, size: pageSize })
          : await notificationService.getNotifications({ page, size: pageSize });

      setNotifications(res?.content || []);
      setTotalPages(res?.totalPages || 0);
      setTotalElements(res?.totalElements || 0);
    } catch (err) {
      setError(err?.message || 'Failed to load notifications');
    } finally {
      setLoading(false);
    }
  }, [activeTab, page, pageSize]);

  useEffect(() => {
    fetchNotifications();
    fetchUnreadCount();
  }, [fetchNotifications, fetchUnreadCount]);

  const handleTabChange = (tab) => {
    if (tab !== activeTab) {
      setActiveTab(tab);
      setPage(0);
    }
  };

  const handleMarkAsRead = async (id) => {
    setMarkingId(id);
    try {
      const updated = await notificationService.markAsRead(id);
      // Update local state in place
      setNotifications((prev) =>
        prev.map((n) => (n.id === id ? { ...n, read: true, readAt: updated.readAt } : n))
      );
      setUnreadCount((prev) => Math.max(0, prev - 1));
      if (activeTab === 'unread') {
        // Remove from unread view
        setNotifications((prev) => prev.filter((n) => n.id !== id));
        setTotalElements((prev) => Math.max(0, prev - 1));
      }
    } catch (err) {
      setError(err?.message || 'Failed to mark notification as read');
    } finally {
      setMarkingId(null);
    }
  };

  const handleMarkAllAsRead = async () => {
    setIsMarkingAll(true);
    try {
      await notificationService.markAllAsRead();
      setUnreadCount(0);
      await fetchNotifications();
    } catch (err) {
      setError(err?.message || 'Failed to mark all notifications as read');
    } finally {
      setIsMarkingAll(false);
    }
  };

  return (
    <PageContainer>
      <PageHeader
        title="Notification Center"
        description="Stay informed with real-time alerts across task assignments, project changes, application updates, and team milestones."
      >
        <div className="flex items-center space-x-3">
          {unreadCount > 0 && (
            <Button
              variant="outline"
              size="sm"
              onClick={handleMarkAllAsRead}
              disabled={isMarkingAll || loading}
            >
              {isMarkingAll ? 'Marking All...' : 'Mark All as Read'}
            </Button>
          )}
        </div>
      </PageHeader>

      {/* Tabs & Unread Summary */}
      <div className="mt-6 flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 border-b border-gray-200 pb-3">
        <nav className="flex space-x-2" aria-label="Notification filters">
          <button
            type="button"
            aria-pressed={activeTab === 'all'}
            onClick={() => handleTabChange('all')}
            onKeyDown={(e) =>
              handleTabListKeyDown(
                e,
                [
                  { id: 'all', label: 'All Notifications' },
                  { id: 'unread', label: 'Unread' },
                ],
                activeTab,
                handleTabChange
              )
            }
            className={`px-4 py-2 text-sm font-medium rounded-lg focus:outline-none focus:ring-2 focus:ring-brand-500 transition ${
              activeTab === 'all'
                ? 'bg-brand-600 text-white shadow-xs'
                : 'text-gray-600 hover:text-gray-900 hover:bg-gray-100'
            }`}
          >
            All Notifications
          </button>
          <button
            type="button"
            aria-pressed={activeTab === 'unread'}
            onClick={() => handleTabChange('unread')}
            onKeyDown={(e) =>
              handleTabListKeyDown(
                e,
                [
                  { id: 'all', label: 'All Notifications' },
                  { id: 'unread', label: 'Unread' },
                ],
                activeTab,
                handleTabChange
              )
            }
            className={`px-4 py-2 text-sm font-medium rounded-lg focus:outline-none focus:ring-2 focus:ring-brand-500 transition flex items-center space-x-2 ${
              activeTab === 'unread'
                ? 'bg-brand-600 text-white shadow-xs'
                : 'text-gray-600 hover:text-gray-900 hover:bg-gray-100'
            }`}
          >
            <span>Unread</span>
            {unreadCount > 0 && (
              <span
                className={`text-2xs font-bold px-2 py-0.5 rounded-full ${
                  activeTab === 'unread'
                    ? 'bg-white text-brand-700'
                    : 'bg-brand-100 text-brand-700'
                }`}
              >
                {unreadCount}
              </span>
            )}
          </button>
        </nav>

        <div className="text-xs text-gray-500">
          Total: <span className="font-semibold text-gray-800">{totalElements}</span>{' '}
          {activeTab === 'unread' ? 'unread alert(s)' : 'notification(s)'}
        </div>
      </div>

      {/* Main Content */}
      <div className="mt-6">
        {loading ? (
          <LoadingState message="Loading notifications..." />
        ) : error ? (
          <ErrorState message={error} onRetry={fetchNotifications} />
        ) : notifications.length === 0 ? (
          <EmptyState
            title={activeTab === 'unread' ? 'No unread notifications' : 'No notifications'}
            description={
              activeTab === 'unread'
                ? "You're all caught up! There are no unread notifications right now."
                : 'You have not received any notifications yet.'
            }
          />
        ) : (
          <div className="space-y-3">
            {notifications.map((item) => (
              <NotificationItem
                key={item.id}
                notification={item}
                onMarkAsRead={handleMarkAsRead}
                isMarking={markingId === item.id}
              />
            ))}
          </div>
        )}

        {/* Pagination */}
        {!loading && totalPages > 1 && (
          <div className="mt-6 flex items-center justify-between border-t border-gray-200 pt-4">
            <span className="text-xs text-gray-500">
              Page <span className="font-semibold">{page + 1}</span> of{' '}
              <span className="font-semibold">{totalPages}</span>
            </span>

            <div className="flex space-x-2">
              <Button
                variant="outline"
                size="sm"
                disabled={page === 0}
                onClick={() => setPage((p) => Math.max(0, p - 1))}
              >
                Previous
              </Button>
              <Button
                variant="outline"
                size="sm"
                disabled={page >= totalPages - 1}
                onClick={() => setPage((p) => Math.min(totalPages - 1, p + 1))}
              >
                Next
              </Button>
            </div>
          </div>
        )}
      </div>
    </PageContainer>
  );
}
