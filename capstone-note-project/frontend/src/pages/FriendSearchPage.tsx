import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { useAuth } from "../contexts/AuthContext";
import { api } from "../api/api";

import "../styles/MyPage.css";
import "../styles/FriendSearchPage.css";

import searchIcon from "../assets/icon/search.png";

import AccountButton from "../components/AccountButton";
import AI_Assistant from "../components/AI_Assistant";
import Sidebar from "../components/Sidebar";

type FriendSearchUser = {
    userId: number;
    nickname: string;
    email: string;
    status: "NONE" | "REQUESTED" | "RECEIVED" | "ACCEPTED";
};

function FriendSearchPage() {
    const { loginUser } = useAuth();

    const navigate = useNavigate();

    const [searchText, setSearchText] = useState("");
    const [friendSearchText, setFriendSearchText] = useState("");
    const [currentPage, setCurrentPage] = useState(1);
    const [searchUsers, setSearchUsers] = useState<FriendSearchUser[]>([]);

    const USERS_PER_PAGE = 10;

    const totalPages = Math.max(
        1,
        Math.ceil(searchUsers.length / USERS_PER_PAGE)
    );

    const startIndex = (currentPage - 1) * USERS_PER_PAGE;
    const endIndex = startIndex + USERS_PER_PAGE;

    const pagedSearchUsers = searchUsers.slice(
        startIndex,
        endIndex
    );

    // 검색 버튼에서 실제 API를 호출
    const handleFriendSearch = async () => {
        if (!friendSearchText.trim()) {
            setSearchUsers([]);
            return;
        }

        try {
            const response = await api.get("/friends/search", {
                params: {
                    keyword: friendSearchText.trim(),
                },
            });

            setSearchUsers(response.data);
            setCurrentPage(1);
        } catch (error) {
            console.error("친구 검색 실패:", error);
            alert("친구 검색에 실패했습니다.");
        }
    };

    // 친구 추가 버튼
    const handleAddFriend = async (userId: number) => {
        try {
            await api.post(`/friends/requests/${userId}`);

            setSearchUsers((prev) =>
                prev.map((user) =>
                    user.userId === userId
                        ? { ...user, status: "REQUESTED" }
                        : user
                )
            );

            alert("친구 요청을 보냈습니다.");
        } catch (error) {
            console.error("친구 요청 실패:", error);
            alert("친구 요청에 실패했습니다.");
        }
    };

    // 친구 요청 취소
    const handleCancelFriendRequest = async (userId: number) => {
        try {
            await api.delete(`/friends/requests/${userId}`);

            setSearchUsers((prev) =>
                prev.map((user) =>
                    user.userId === userId
                        ? { ...user, status: "NONE" }
                        : user
                )
            );

            alert("친구 요청을 취소했습니다.");
        } catch (error) {
            console.error("친구 요청 취소 실패:", error);
            alert("친구 요청 취소에 실패했습니다.");
        }
    };

    useEffect(() => {
        if (!loginUser) {
            setSearchUsers([]);
            setFriendSearchText("");
            setSearchText("");
            setCurrentPage(1);
        }
    }, [loginUser]);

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
                                className="mypage-tab-button active-tab"
                                onClick={() => navigate("/mypage/friend-search")}
                            >
                                친구 검색
                            </button>

                            <button
                                type="button"
                                className="mypage-tab-button"
                                onClick={() => navigate("/mypage/friend-list")}
                            >
                                친구 목록
                            </button>
                        </div>

                        <div className="friend-search-box">
                            <input
                                type="text"
                                placeholder="찾으시는 사용자를 검색하세요"
                                value={friendSearchText}
                                onChange={(e) =>
                                    setFriendSearchText(e.target.value)
                                }
                                onKeyDown={(e) => {
                                    if (e.key === "Enter") {
                                        handleFriendSearch();
                                    }
                                }}
                            />

                            <button 
                                type="button"
                                className="friend-search-button"
                                onClick={handleFriendSearch}
                            >
                                <img src={searchIcon} alt="친구 검색" />
                            </button>
                        </div>

                        <h3 className="friend-section-title">
                            친구 검색결과 : 총{" "}
                            <span className="friend-result-count">
                                {searchUsers.length}
                            </span>
                            건
                        </h3>

                        <div className="friend-search-table">

                            <div className="friend-search-header">
                                <span>이름</span>
                                <span>친구 상태</span>
                                <span>프로필 보기</span>
                            </div>

                            {pagedSearchUsers.map((user) => (
                                <div
                                    key={user.userId}
                                    className="friend-search-row"
                                >
                                    <span className="friend-search-name">
                                        {user.nickname}
                                    </span>

                                    <div className="friend-search-status">
                                        {user.status === "REQUESTED" && (
                                            <button
                                                type="button"
                                                className="friend-cancel-button"
                                                onClick={() => handleCancelFriendRequest(user.userId)}
                                            >
                                                - 취소하기
                                            </button>
                                        )}

                                        {user.status === "NONE" && (
                                            <button
                                                type="button"
                                                className="friend-add-button"
                                                onClick={() => handleAddFriend(user.userId)}
                                            >
                                                + 추가하기
                                            </button>
                                        )}

                                        {user.status === "RECEIVED" && (
                                            <span className="friend-status-text">
                                                요청 받음
                                            </span>
                                        )}

                                        {user.status === "ACCEPTED" && (
                                            <span className="friend-status-text">
                                                친구
                                            </span>
                                        )}
                                    </div>

                                    <div className="friend-search-profile">
                                        <button
                                            type="button"
                                            className="friend-profile-button"
                                            onClick={() => navigate(`/friend/${user.userId}`)}
                                        >
                                            ←  보러가기
                                        </button>
                                    </div>
                                </div>
                            ))}

                            <div className="friend-pagination">

                                <button 
                                    type="button"
                                    onClick={() => 
                                        setCurrentPage((prev) => Math.max(prev - 1, 1))
                                    }
                                    disabled={currentPage === 1}
                                >
                                    ‹
                                </button>

                                {Array.from(
                                    { length: totalPages },
                                    (_, index) => index + 1
                                ).map((page) => (
                                    <button
                                        key={page}
                                        type="button"
                                        className={ currentPage === page ? "active-page" : "" }
                                        onClick={() => setCurrentPage(page)}
                                    >
                                        {page}
                                    </button>
                                ))}

                                <button
                                    type="button"
                                    onClick={() => {
                                        setCurrentPage((prev) => Math.min(prev + 1, totalPages))
                                    }}
                                    disabled={currentPage === totalPages}
                                >
                                    ›
                                </button>
                            </div>
                        </div>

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

export default FriendSearchPage;