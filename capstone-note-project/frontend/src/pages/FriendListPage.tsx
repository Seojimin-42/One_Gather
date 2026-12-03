import { useEffect, useState } from "react";
import { useNavigate, useLocation } from "react-router-dom";
import { useAuth } from "../contexts/AuthContext";
import { api } from "../api/api";

import "../styles/MyPage.css";
import "../styles/FriendListPage.css";

import searchIcon from "../assets/icon/search.png";

import AccountButton from "../components/AccountButton";
import AI_Assistant from "../components/AI_Assistant";
import Sidebar from "../components/Sidebar";

type FriendUser = {
    requestId: number;
    userId: number;
    nickname: string;
    email: string;
};

type FriendRequest = {
    requestId: number;
    userId: number;
    nickname: string;
    email: string;
}

function FriendListPage() {
    const { loginUser } = useAuth();

    const navigate = useNavigate();
    const location = useLocation();

    const [searchText, setSearchText] = useState("");
    const [friendSearchText, setFriendSearchText] = useState("");
    const [friendCurrentPage, setFriendCurrentPage] = useState(1);
    const [requestCurrentPage, setRequestCurrentPage] = useState(1);

    const [friends, setFriends] = useState<FriendUser[]>([]);
    const [friendRequests, setFriendRequests] = useState<FriendRequest[]>([]);


    const ITEMS_PER_PAGE = 10;

    const filteredFriends = friends.filter((friend) =>
        friend.nickname
            .toLowerCase()
            .includes(friendSearchText.trim().toLowerCase())
    );

    const friendTotalPages = Math.max(
        1,
        Math.ceil(filteredFriends.length / ITEMS_PER_PAGE)
    );

    const friendStartIndex = (friendCurrentPage - 1) * ITEMS_PER_PAGE;

    const friendEndIndex = friendStartIndex + ITEMS_PER_PAGE;

    const pagedFriends = filteredFriends.slice(
        friendStartIndex,
        friendEndIndex
    );

    const requestTotalPages = Math.max(
        1,
        Math.ceil(friendRequests.length / ITEMS_PER_PAGE)
    );

    const requestStartIndex = (requestCurrentPage - 1) * ITEMS_PER_PAGE;

    const requestEndIndex = requestStartIndex + ITEMS_PER_PAGE;

    const pagedFriendRequests = friendRequests.slice(
        requestStartIndex,
        requestEndIndex
    );

    // 실제 api 불러옴.
    useEffect(() => {
        // 로그아웃 상태라면 기존 사용자 데이터 초기화
        if (!loginUser) {
            setFriends([]);
            setFriendRequests([]);
            setFriendSearchText("");
            setSearchText("");
            setFriendCurrentPage(1);
            setRequestCurrentPage(1);
            return;
        }

        const fetchFriendData = async () => {
            try {
                const [friendsResponse, requestsResponse] =
                    await Promise.all([
                        api.get("/friends"),
                        api.get("/friends/requests"),
                    ]);

                setFriends(friendsResponse.data);
                setFriendRequests(requestsResponse.data);

            } catch (error) {
                console.error("친구 데이터 조회 실패:", error);
            }
        };

        fetchFriendData();
    }, [loginUser]);

    // 친구 요청 알림으로 이동한 경우 해당 영역으로 스크롤
    useEffect(() => {
        if (location.hash !== "#friend-requests") return;

        const requestSection = document.getElementById("friend-requests");

        requestSection?.scrollIntoView({
            behavior: "smooth",
            block: "start",
        });

    }, [location.hash]);

    // 친구 해제 함수
    const handleRemoveFriend = async (userId: number) => {
        const confirmed = window.confirm(
            "친구를 해제하시겠습니까?"
        );

        if (!confirmed) return;

        try {
            await api.delete(`/friends/${userId}`);

            setFriends((prev) =>
                prev.filter((friend) => friend.userId !== userId)
            );

            alert("친구를 해제했습니다.");
        } catch (error) {
            console.error("친구 해제 실패:", error);
            alert("친구 해제에 실패했습니다.");
        }
    };

    // 친구 요청 수락 함수
    const handleAcceptRequest = async (requestId: number) => {
        try {
            await api.post(
                `/friends/requests/${requestId}/accept`
            );

            const acceptedRequest = friendRequests.find(
                (request) => request.requestId === requestId
            );

            if (acceptedRequest) {
                setFriends((prev) => [
                    ...prev,
                    acceptedRequest,
                ]);
            }

            setFriendRequests((prev) =>
                prev.filter(
                    (request) => request.requestId !== requestId
                )
            );

            alert("친구 요청을 수락했습니다.");
        } catch (error) {
            console.error("친구 요청 수락 실패:", error);
            alert("친구 요청 수락에 실패했습니다.");
        }
    };

    // 친구 요청 거절 함수
    const handleRejectRequest = async (requestId: number) => {
        try {
            await api.delete(
                `/friends/requests/${requestId}/reject`
            );

            setFriendRequests((prev) =>
                prev.filter(
                    (request) => request.requestId !== requestId
                )
            );

            alert("친구 요청을 거절했습니다.");
        } catch (error) {
            console.error("친구 요청 거절 실패:", error);
            alert("친구 요청 거절에 실패했습니다.");
        }
    };

    return (
        <div className="page">
            <div className="layout">

                <Sidebar />

                <main className="main mypage-main">

                    <div className="topbar">
                        <div className="search-box">
                            <input
                                type="text"
                                placeholder="원하는 노트를 검색하세요"
                                value={searchText}
                                onChange={(e) => setSearchText(e.target.value)}
                            />

                            <img
                                className="search-icon"
                                src={searchIcon}
                                alt="검색"
                            />
                        </div>

                        <AccountButton />
                    </div>

                    <section className="mypage-content">

                        <h2>마이페이지</h2>

                        <div className="mypage-tabs">

                            <button
                                type="button"
                                className="mypage-tab-button"
                                onClick={() => navigate("/mypage/info")}
                            >
                                내 정보
                            </button>

                            <button
                                type="button"
                                className="mypage-tab-button"
                                onClick={() => navigate("/mypage/friend-search")}
                            >
                                친구 검색
                            </button>

                            <button
                                type="button"
                                className="mypage-tab-button active-tab"
                                onClick={() => navigate("/mypage/friend-list")}
                            >
                                친구 목록
                            </button>
                        </div>

                        <div className="friend-list-search-box">
                            <input
                                type="text"
                                placeholder="찾으시는 사용자를 검색하세요"
                                value={friendSearchText}
                                onChange={(e) => {
                                    setFriendSearchText(e.target.value);
                                    setFriendCurrentPage(1);
                                }}
                            />

                            <button 
                                type="button"
                                className="friend-list-search-button"    
                            >
                                <img src={searchIcon} alt="친구 검색" />
                            </button>
                        </div>

                        <h3 className="friend-list-result-summary">
                            친구 검색결과 : 총{" "}
                            <span className="friend-result-count">
                                {filteredFriends.length}
                            </span>
                            건
                        </h3>

                        <div className="friend-list-table">

                            <div className="friend-list-header">
                                <span>이름</span>
                                <span>친구 상태</span>
                                <span>페이지 보기</span>
                            </div>

                            {pagedFriends.map((friend) => (
                                <div
                                    key={friend.userId}
                                    className="friend-list-row"
                                >
                                    <span className="friend-list-name">
                                        {friend.nickname}
                                    </span>

                                    <div className="friend-list-status">
                                        <button
                                            type="button"
                                            className="friend-remove-button"
                                            onClick={() => handleRemoveFriend(friend.userId)}
                                        >
                                            - 해제하기
                                        </button>
                                    </div>

                                    <div className="friend-list-profile">
                                        <button
                                            type="button"
                                            className="friend-list-profile-button"
                                            onClick={() => navigate(`/friend/${friend.userId}`)}
                                        >
                                            ←  보러가기
                                        </button>
                                    </div>
                                </div>
                            ))}

                            <div className="friend-list-pagination">

                                <button 
                                    type="button"
                                    onClick={() => 
                                        setFriendCurrentPage((prev) => Math.max(prev - 1, 1))
                                    }
                                    disabled={friendCurrentPage === 1}
                                >
                                    ‹
                                </button>

                                {Array.from(
                                    { length: friendTotalPages },
                                    (_, index) => index + 1
                                ).map((page) => (
                                    <button
                                        key={page}
                                        type="button"
                                        className={ friendCurrentPage === page ? "active-page" : "" }
                                        onClick={() => setFriendCurrentPage(page)}
                                    >
                                        {page}
                                    </button>
                                ))}

                                <button
                                    type="button"
                                    onClick={() => {
                                        setFriendCurrentPage((prev) => Math.min(prev + 1, friendTotalPages))
                                    }}
                                    disabled={friendCurrentPage === friendTotalPages}
                                >
                                    ›
                                </button>
                            </div>
                        </div>

                        <section 
                            id="friend-requests"
                            className="friend-request-section"
                            style={{ scrollMarginTop: "80px" }}
                        >
                            
                            <h3 className="friend-request-title">
                                친구 요청
                            </h3>

                            <div className="friend-request-table">

                                <div className="friend-request-header">
                                    <span>이름</span>
                                    <span>요청 상태</span>
                                    <span>페이지 보기</span>
                                </div>

                                {pagedFriendRequests.map((request) => (
                                    <div
                                        key={request.requestId}
                                        className="friend-request-row"
                                    >
                                        <span className="friend-request-name">
                                            {request.nickname}
                                        </span>

                                        <div className="friend-request-actions">
                                            
                                            <button
                                                type="button"
                                                className="friend-accept-button"
                                                onClick={() =>
                                                    handleAcceptRequest(request.requestId)
                                                }
                                            >
                                                수락
                                            </button>

                                            <button
                                                type="button"
                                                className="friend-reject-button"
                                                onClick={() =>
                                                    handleRejectRequest(request.requestId)
                                                }
                                            >
                                                거절
                                            </button>
                                        </div>

                                        <div className="friend-request-profile">
                                            <button
                                                type="button"
                                                className="friend-request-profile-button"
                                            >
                                                ←  보러가기
                                            </button>
                                        </div>
                                    </div>
                                ))}
                            </div>

                            <div className="friend-request-pagination">

                                <button 
                                    type="button"
                                    onClick={() => 
                                        setRequestCurrentPage((prev) => Math.max(prev - 1, 1))
                                    }
                                    disabled={requestCurrentPage === 1}
                                >
                                    ‹
                                </button>

                                {Array.from(
                                    { length: requestTotalPages },
                                    (_, index) => index + 1
                                ).map((page) => (
                                    <button
                                        key={page}
                                        type="button"
                                        className={ requestCurrentPage === page ? "active-page" : "" }
                                        onClick={() => setRequestCurrentPage(page)}
                                    >
                                        {page}
                                    </button>
                                ))}

                                <button
                                    type="button"
                                    onClick={() => {
                                        setRequestCurrentPage((prev) => Math.min(prev + 1, requestTotalPages))
                                    }}
                                    disabled={requestCurrentPage === requestTotalPages}
                                >
                                    ›
                                </button>
                            </div>
                        </section>

                    </section>
                </main>

                {loginUser && (
                    <AI_Assistant 
                        noteContent=""
                        userId={loginUser.id}
                    />
                )}
            </div>
        </div>
    );
}

export default FriendListPage;