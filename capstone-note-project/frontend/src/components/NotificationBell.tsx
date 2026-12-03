import { useEffect, useRef, useState } from "react";
import { ArrowLeft, Bell, Settings, MoreHorizontal } from "lucide-react";
import { useNavigate, useLocation } from "react-router-dom";
import { api } from "../api/api";
import { useAuth } from "../contexts/AuthContext";

import "../styles/NotificationBell.css";

type NotificationSettings = {
    friendRequestEnabled: boolean;
    commentEnabled: boolean;
    likeEnabled: boolean;
};

type NotificationItem = {
    id: number;
    senderId: number;
    senderNickname: string;
    noteId: number | null;
    noteTitle: string | null;
    type: "FRIEND_REQUEST" | "COMMENT" | "LIKE";
    read: boolean;
    createdAt: string;
};


function NotificationBell() {
    const { loginUser } = useAuth();

    const [isOpen, setIsOpen] = useState(false);
    const [view, setView] = useState<"list" | "settings">("list");
    const [unreadCount, setUnreadCount] = useState(0);
    
    const [notifications, setNotifications] = useState<NotificationItem[]>([]);
    const [isNotificationLoading, setIsNotificationLoading] = useState(false);

    // 삭제 메뉴가 열린 알림 ID
    const [openMenuId, setOpenMenuId] = useState<number | null>(null);

    // 알림 클릭 및 삭제 중 중복 요청 방지
    const [processingId, setProcessingId] = useState<number | null>(null);

    const [notificationSettings, setNotificationSettings] =
        useState<NotificationSettings>({
            friendRequestEnabled: false,
            commentEnabled: false,
            likeEnabled: false,
        });

    const [isSettingsLoading, setIsSettingsLoading] = useState(false);
    const [isSettingsSaving, setIsSettingsSaving] = useState(false);

    const notificationRef = useRef<HTMLDivElement>(null);
    
    const navigate = useNavigate();

    // 로그인 사용자 변경 시 읽지 않은 알림 개수 조회
    useEffect(() => {
        let cancelled = false;

        if (!loginUser) {
            setUnreadCount(0);
            setNotifications([]);
            setIsOpen(false);
            return;
        }

        const fetchUnreadCount = async () => {
            try {
                const response = await api.get<{ unreadCount: number }>(
                    "/notifications/unread-count"
                );

                if (!cancelled) {
                    setUnreadCount(response.data.unreadCount);
                }
            } catch (error) {
                console.error("알림 개수 조회 실패:", error);
            }
        };
        void fetchUnreadCount();

        return () => {
            cancelled = true;
        };
    }, [loginUser?.id]);

    // 팝업 바깥쪽 클릭 시 닫기
    useEffect(() => {
        const handleOutsideClick = (event: MouseEvent) => {
            if (
                notificationRef.current &&
                !notificationRef.current.contains(event.target as Node)
            ) {
                setIsOpen(false);
            }
        };

        document.addEventListener("mousedown", handleOutsideClick);

        return () => {
            document.removeEventListener("mousedown", handleOutsideClick);
        };
    }, []);

    
    // 알림 목록 및 읽지 않은 개수 조회
    const fetchNotifications = async () => {
        setIsNotificationLoading(true);

        try {
            const [listResponse, countResponse] = await Promise.all([
                api.get<NotificationItem[]>("/notifications"),
                api.get<{ unreadCount: number }>("/notifications/unread-count"),
            ]);

            setNotifications(listResponse.data);
            setUnreadCount(countResponse.data.unreadCount);

        } catch (error) {
            console.error("알림 목록 조회 실패:", error);
        } finally {
            setIsNotificationLoading(false);
        }
    };

    // 종 버튼 클릭
    const handleBellClick = () => {
        if (!isOpen) {
            void fetchNotifications();
        }

        setIsOpen((prev) => !prev);
        setView("list");
    };


    // 알림 설정 조회
    const fetchNotificationSettings = async () => {
        setIsSettingsLoading(true);

        try {
            const response = await api.get<NotificationSettings>(
                "/notifications/settings"
            );

            setNotificationSettings(response.data);
        } catch (error) {
            console.error("알림 설정 조회 실패:", error);
            alert("알림 설정을 불러오지 못했습니다.");
        } finally {
            setIsSettingsLoading(false);
        }
    };

    // 알림 설정 화면으로 전환
    const handleOpenSettings = async () => {
        await fetchNotificationSettings();
        setView("settings");
    };

    // 알림 설정 변경
    const handleToggleSetting = async (
        key: keyof NotificationSettings
    ) => {
        if (isSettingsSaving || isSettingsLoading) return;

        const updatedSettings = {
            ...notificationSettings,
            [key]: !notificationSettings[key],
        };

        setIsSettingsSaving(true);

        try {
            const response = await api.put<NotificationSettings>(
                "/notifications/settings",
                updatedSettings
            );

            setNotificationSettings(response.data);
        } catch (error) {
            console.error("알림 설정 변경 실패:", error);
            alert("알림 설정 변경에 실패했습니다.");
        } finally {
            setIsSettingsSaving(false);
        }
    };

    // 알림 종류에 따른 제목
    const getNotificationTitle = (type: NotificationItem["type"]) => {
        switch (type) {
            case "FRIEND_REQUEST":
                return "친구 요청";
            case "COMMENT":
                return "댓글";
            case "LIKE":
                return "좋아요";
        }
    };

    // 알림 종류에 따른 내용
    const getNotificationMessage = (item: NotificationItem) => {
        switch (item.type) {
            case "FRIEND_REQUEST":
                return `${item.senderNickname}님이 친구 요청을 보냈어요.`;

            case "COMMENT":
                return `${item.senderNickname}님이 ${item.noteTitle ?? "노트"}에 댓글을 작성했어요.`;

            case "LIKE":
                return `${item.senderNickname}님이 ${item.noteTitle ?? "노트"}를 좋아합니다.`;
        }
    };

    // 알림 시간 표시
    const getRelativeTime = (createdAt: string) => {
        const diff = Math.max(
            0,
            Date.now() - new Date(createdAt).getTime()
        );

        const minutes = Math.floor(diff / 60000);
        const hours = Math.floor(minutes / 60);
        const days = Math.floor(hours / 24);

        if (minutes < 1) return "방금 전";
        if (minutes < 60) return `${minutes}분 전`;
        if (hours < 24) return `${hours}시간 전`;
        return `${days}일 전`;
    };

    // 알림 클릭 → 읽음 처리 → 페이지 이동
    const handleNotificationClick = async (item: NotificationItem) => {
        if (processingId !== null) return;

        setProcessingId(item.id);

        try {
            // 아직 읽지 않은 알림만 읽음 처리
            if (!item.read) {
                await api.patch(`/notifications/${item.id}/read`);

                // 화면의 읽음 상태 즉시 변경
                setNotifications((prev) =>
                    prev.map((notification) =>
                        notification.id === item.id
                            ? {...notification, read: true}
                            : notification
                    )
                );

                setUnreadCount((prev) => Math.max(0, prev - 1));
            }

            setOpenMenuId(null);
            setIsOpen(false);

            // 댓글 및 좋아요 알림 → 해당 노트로 이동
            if (item.type === "COMMENT" || item.type === "LIKE") {
                if (item.noteId !== null) {
                    navigate(`/notes/${item.noteId}`);
                }
            }

            // 친구 요청 알림 → 마이페이지로 이동
            if (item.type === "FRIEND_REQUEST") {
                navigate("/mypage/friend-list#friend-requests");
            }
        } catch (error) {
            console.error("알림 읽음 처리 실패:", error);
            alert("알림을 처리하지 못했습니다.");
        } finally {
            setProcessingId(null);
        }
    };

    // 개별 알림 삭제
    const handleDeleteNotification = async (
        item: NotificationItem
    ) => {
        if (processingId !== null) return;

        setProcessingId(item.id);

        try {
            await api.delete(`/notifications/${item.id}`);

            // 삭제한 알림을 목록에서 제거
            setNotifications((prev) =>
                prev.filter((notification) => notification.id !== item.id)
            );

            // 읽지 않은 알림을 삭제했다면 개수 감소
            if (!item.read) {
                setUnreadCount((prev) => Math.max(0, prev - 1));
            }

            setOpenMenuId(null);
        } catch (error) {
            console.error("알림 삭제 실패:", error);
            alert("알림 삭제에 실패했습니다.");
        } finally {
            setProcessingId(null);
        }
    };

    return (
        <div className="notification-container" ref={notificationRef}>

            <button
                type="button"
                className={`notification-bell-button ${isOpen ? "active" : ""}`}
                onClick={handleBellClick}
                aria-label="알림"
                aria-expanded={isOpen}
            >
                <Bell size={24} />
                <span>{unreadCount}</span>
            </button>

            {isOpen && (
                <div className="notification-popup">

                    {view == "list" ? (
                        <>
                            <div className="notification-popup-header">
                                <span>알 림</span>

                                <button
                                    type="button"
                                    className="notification-header-button"
                                    onClick={handleOpenSettings}
                                    aria-label="알림 설정"
                                >
                                    <Settings size={21} />
                                </button>
                            </div>  
                            
                            <div className="notification-popup-content">

                                {isNotificationLoading ? (
                                    <p className="notification-placeholder">
                                        알림을 불러오는 중입니다.
                                    </p>
                                ) : notifications.length === 0 ? (
                                    <p className="notification-placeholder">
                                        새로운 알림이 없습니다.
                                    </p>
                                ) : (
                                    <div className="notification-list">

                                        {notifications.map((item) => (
                                            <div
                                                key={item.id}
                                                className={`notification-item ${
                                                    item.read ? "read" : "unread"
                                                }`}
                                            >
                                                {/* 알림을 클릭하면 읽음 처리 후 이동 */}
                                                <button
                                                    type="button"
                                                    className="notification-item-clickable"
                                                    onClick={() => handleNotificationClick(item)}
                                                    disabled={processingId !== null}
                                                >
                                                    <div className="notification-item-top">
                                                        <span className="notification-item-title">
                                                            {item.type === "FRIEND_REQUEST" && "👤"}
                                                            {item.type === "COMMENT" && "💬"}
                                                            {item.type === "LIKE" && "❤️"}
                                                            {" "}
                                                            {getNotificationTitle(item.type)}
                                                        </span>

                                                        <span className="notification-item-time">
                                                            {getRelativeTime(item.createdAt)}
                                                        </span>
                                                    </div>

                                                    <p className="notification-item-message">
                                                        {getNotificationMessage(item)}
                                                    </p>
                                                </button>
                                            
                                                {/* 더보기 버튼 및 삭제 메뉴 */}
                                                <div className="notification-item-actions">

                                                    <button
                                                        type="button"
                                                        className="notification-more-button"
                                                        aria-label="알림 메뉴"
                                                        aria-expanded={openMenuId === item.id}
                                                        onClick={() =>
                                                            setOpenMenuId((prev) =>
                                                                prev === item.id ? null : item.id
                                                            )
                                                        }
                                                        disabled={processingId !== null}
                                                    >
                                                        <MoreHorizontal size={20} />
                                                    </button>

                                                    {openMenuId === item.id && (
                                                        <div className="notification-item-menu">
                                                            <button
                                                                type="button"
                                                                className="notification-delete-button"
                                                                onClick={() => handleDeleteNotification(item)}
                                                                disabled={processingId !== null}
                                                            >
                                                                삭제
                                                            </button>
                                                        </div>
                                                    )}
                                                </div>
                                            </div>
                                        ))}
                                    </div>
                                )}
                            </div>

                        </>
                    ) : (
                        <>
                            {/* 알림 설정 헤더 */}
                            <div className="notification-popup-header">
                                <span>알 림 설 정</span>

                                <button
                                    type="button"
                                    className="notification-header-button"
                                    onClick={() => setView("list")}
                                    aria-label="알림 목록으로 돌아가기"
                                >
                                    <ArrowLeft size={22} />
                                </button>
                            </div>

                            {/* 알림 설정 토글 */}
                            <div className="notification-popup-content">

                                {([
                                    {
                                        key: "friendRequestEnabled",
                                        label: "친구 요청 알림",
                                    },
                                    {
                                        key: "commentEnabled",
                                        label: "댓글 알림",
                                    },
                                    {
                                        key: "likeEnabled",
                                        label: "좋아요 알림",
                                    },
                                ] as const).map((item) => (

                                    <div
                                        className="notification-setting-row"
                                        key={item.key}
                                    >
                                        <span className="notification-setting-label">
                                            {item.label}
                                        </span>

                                        <button
                                            type="button"
                                            role="switch"
                                            aria-label={item.label}
                                            aria-checked={notificationSettings[item.key]}
                                            className={`notification-setting-toggle ${
                                                notificationSettings[item.key]
                                                    ? "on"
                                                    : "off"
                                            }`}
                                            onClick={() => handleToggleSetting(item.key)}
                                            disabled={isSettingsLoading || isSettingsSaving}
                                        >
                                            <span className="notification-setting-toggle-thumb" />
                                        </button>
                                    </div>
                                ))}
                            </div>
                        </>
                    )}
                </div>
            )}
        </div>
    );
}

export default NotificationBell;