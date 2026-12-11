package com.blogsphere.service;

import com.blogsphere.entity.Follow;
import com.blogsphere.entity.Notification;
import com.blogsphere.entity.Post;
import com.blogsphere.entity.User;
import com.blogsphere.repository.FollowRepository;
import com.blogsphere.repository.NotificationRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;

@Service
public class NotificationService {

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private FollowRepository followRepository;

    @Autowired
    private NotificationSseService notificationSseService;

    @Transactional
    public void createNotification(User recipient, User actor, String type, String message, String targetUrl) {
        if (recipient.getId().equals(actor.getId())) {
            return; // Don't notify oneself
        }
        Notification notification = notificationRepository.save(new Notification(recipient, actor, type, message, targetUrl));
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    publishWithoutAffectingPersistence(notification);
                }
            });
        } else {
            publishWithoutAffectingPersistence(notification);
        }
    }

    private void publishWithoutAffectingPersistence(Notification notification) {
        try {
            notificationSseService.publish(notification);
        } catch (RuntimeException ignored) {
            // A broken stream must never roll back or fail the action that created the notification.
        }
    }

    @Transactional
    public void notifyFollowersNewPost(User author, Post post) {
        List<Follow> followers = followRepository.findByFollowing(author);
        String targetUrl = "/blog-detail.html?id=" + post.getId();
        for (Follow follow : followers) {
            User recipient = follow.getFollower();
            if (recipient == null || recipient.getId().equals(author.getId())
                    || notificationRepository.existsByRecipientAndTypeAndTargetUrl(recipient, "AUTHOR_NEW_POST", targetUrl)) {
                continue;
            }
            createNotification(
                recipient,
                author,
                "AUTHOR_NEW_POST",
                author.getFullName() + " published \"" + post.getTitle() + "\" (blog #" + post.getId() + ").",
                targetUrl
            );
        }
    }

    public List<Notification> getUserNotifications(User user) {
        return notificationRepository.findByRecipientOrderByCreatedAtDesc(user);
    }

    public List<Notification> getNotificationsAfter(User user, Long notificationId) {
        return notificationRepository.findByRecipientAndIdGreaterThanOrderByIdAsc(user, notificationId);
    }

    public long getUnreadCount(User user) {
        return notificationRepository.countByRecipientAndIsReadFalse(user);
    }

    @Transactional
    public void markAsRead(Long notificationId, User user) {
        notificationRepository.findById(notificationId).ifPresent(notification -> {
            if (notification.getRecipient().getId().equals(user.getId())) {
                notification.setRead(true);
                notificationRepository.save(notification);
            }
        });
    }

    @Transactional
    public void markAllAsRead(User user) {
        List<Notification> list = notificationRepository.findByRecipientOrderByCreatedAtDesc(user);
        for (Notification n : list) {
            n.setRead(true);
        }
        notificationRepository.saveAll(list);
    }
}
