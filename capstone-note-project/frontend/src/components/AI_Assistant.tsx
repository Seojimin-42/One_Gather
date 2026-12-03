import { useState } from "react";
import { ArrowLeft, History, Settings } from "lucide-react";
import ReactMarkdown from "react-markdown";
import remarkGfm from "remark-gfm";
import AI_Character from "../assets/ai/AI_character.png";
import AI_Character_Background from "../assets/ai/AI_character_background.png";
import AI_Character_Smile from "../assets/ai/AI_character_smile.png";
import closeIcon from "../assets/icon/close.png";
import summaryIcon from "../assets/icon/summary.png";
import questionIcon from "../assets/icon/question.png";
import enterIcon from "../assets/icon/enter.png";

import "../styles/AI_Assistant.css";

type AIAssistantProps = {
    noteContent: string;
    userId: number;
    noteId?: number;
    isFriendView?: boolean;
    onToolsComplete?: () => void;
};

type StudyReview = {
    keywords: string[];
    keyPoints: string[];
    questions: string[];
}

const AI_Assistant = ({ noteContent, userId, noteId, isFriendView = false, onToolsComplete }: AIAssistantProps) => {

    const [isOpen, setIsOpen] = useState(false);

    // 챗봇 화면 구분
    const [chatView, setChatView] = useState<"menu" | "chat">("menu");
    const [question, setQuestion] = useState("");
    const [isLoading, setIsLoading] = useState(false);

    // 챗봇 검색 및 내부 도구 호출 범위
    type SearchScope = "current" | "all" | "tools";

    const [searchScope, setSearchScope] = useState<SearchScope>("current");

    // 마지막으로 대화한 기능
    const [lastChatScope, setLastChatScope] = useState<SearchScope>("current");

    type Message = {
        role: "user" | "assistant";
        content: string;
    };

    // 기능별 대화 내역 관리
    const [messagesByScope, setMessagesByScope] = useState<
        Record<SearchScope, Message[]>
    >({
        current: [],
        all: [],
        tools: [],
    });

    // 현재 선택된 기능의 대화 내역
    const messages = messagesByScope[searchScope];

    // 전체 대화 내역 존재 여부
    const hasChatHistory = Object.values(messagesByScope)
        .some((history) => history.length > 0);

    // 기능별 메시지 갱신
    const updateMessages = (
        scope: SearchScope,
        updater: (prev: Message[]) => Message[]
    ) => {
        setMessagesByScope((prev) => ({
            ...prev,
            [scope]: updater(prev[scope]),
        }));
    };

    // 프롬프트 템플릿과 역할 설정
    const ROLE_SUMMARY = "현재 노트를 핵심 위주로 요약하는 학습 도우미";
    const ROLE_QUESTION = "현재 노트를 바탕으로 사용자의 질문에 답변하는 학습 도우미";
    const ROLE_FREE = "일반적인 학습 질문에 친절하고 간단하게 답변하는 학습 도우미";

    const [selectedRole, setSelectedRole] = useState(ROLE_FREE);

    const handleSend = async (
        role: string,
        message: string = question,
        scope: SearchScope = searchScope  
    ) => {
        if (!message.trim() || isLoading) return;

        // 현재 요청의 대화 범위 저장
        setSearchScope(scope);
        setLastChatScope(scope);

        setChatView("chat");

        const currentQuestion = message;

        // 친구 메인 페이지 및 읽기 전용 노트에서 내부 도구 호출 제한
        if (isFriendView && scope === "tools") {
            updateMessages(scope, (prev) => [
                ...prev,
                {
                    role: "user",
                    content: currentQuestion
                },
                {
                    role: "assistant",
                    content: noteId != null
                        ? "현재 노트에 대한 관리 권한이 없습니다. 노트 요약 및 복습 기능을 이용해 주세요. 😊"
                        : "다른 사용자의 메인 페이지에서는 노트 관리 기능을 사용할 수 없습니다. 본인의 메인 페이지에서 이용해 주세요. 😊"
                }
            ]);

            setQuestion("");
            setSelectedRole(ROLE_FREE);

            return;
        }

        // 메시지 출력
        updateMessages(scope, (prev) => [
            ...prev,
            { role: "user", content: currentQuestion },
            { role: "assistant", content: "" },
        ]);

        setQuestion("");
        setIsLoading(true);

        try {
            let url = "";

            if (scope === "current") {
                url =
                    `/api/ai/chat-stream-model` +
                    `?question=${encodeURIComponent(currentQuestion)}` +
                    `&role=${encodeURIComponent(role)}` +
                    `&noteContent=${encodeURIComponent(noteContent)}` +
                    (noteId != null ? `&noteId=${noteId}` : "");

            } else if (scope === "all") {
                url =
                    `/api/ai/chat-all-notes` +
                    `?question=${encodeURIComponent(currentQuestion)}` +
                    `&role=${encodeURIComponent(role)}`;

            } else if (scope === "tools") {
                url =
                    `/api/ai/chat-tools` +
                    `?question=${encodeURIComponent(currentQuestion)}` +
                    `&role=${encodeURIComponent(role)}` +
                    (noteId != null ? `&noteId=${noteId}` : "");
            }

            // AI 챗봇 및 스트리밍 답변
            const response = await fetch(url, {
                method: "POST",
            });

            if (!response.ok || !response.body) {
                throw new Error("AI 응답을 불러오지 못했습니다.");
            }

            const reader = response.body.getReader();
            const decoder = new TextDecoder("utf-8");

            while (true) {
                const { done, value } = await reader.read();

                if (done) break;

                const chunk = decoder.decode(value, { stream: true });

                updateMessages(scope, (prev) => {
                    const updated = [...prev];
                    const lastIndex = updated.length - 1;

                    updated[lastIndex] = {
                        ...updated[lastIndex],
                        content: updated[lastIndex].content + chunk,
                    };

                    return updated;
                });
            }

            // 내부 도구 호출 완료 후 화면 데이터 갱신
            if (scope === "tools") {
                onToolsComplete?.();
            }

        } catch (error) {
            console.error("AI 요청 실패:", error);
            
            updateMessages(scope, (prev) => {
                const updated = [...prev];
                const lastIndex = updated.length - 1;

                updated[lastIndex] = {
                    role: "assistant",
                    content: "응답을 불러오는 중 오류가 발생했습니다.",
                }

                return updated;
            });
        } finally {
            setIsLoading(false);

            setSelectedRole(ROLE_FREE); // 질문 한 번 끝나면 다시 기본 자유 질문 모드
        }
    };

    const handleReviewNote = async () => {

        if (isLoading) return;

        // 복습하기는 현재 노트 대화에 저장
        setSearchScope("current");
        setLastChatScope("current");
        
        setChatView("chat");

        // 현재 노트 내용이 없으면 안내 메시지만 출력
        if (!noteContent.trim()) {
            updateMessages("current", (prev) => [
                ...prev,
                {
                    role: "assistant",
                    content: "현재 복습할 노트 내용이 없습니다. 노트를 열고 다시 시도해 주세요. 😊"
                }
            ]);

            return;
        }

        updateMessages("current", (prev) => [
            ...prev,
            {
                role: "user",
                content: "현재 노트를 복습할 수 있게 정리해줘."
            },
            {
                role: "assistant",
                content: ""
            }
        ]);

        setIsLoading(true);

        // 구조화 출력
        try {
            const response = await fetch(
                `/api/ai/review-note?noteContent=${encodeURIComponent(noteContent)}` +
                (noteId != null ? `&noteId=${noteId}` : ""),
                {
                    method: "POST",
                }
            );

            if(!response.ok) {
                throw new Error("복습 내용을 불러오지 못했습니다.");
            }

            const data: StudyReview = await response.json();

            const reviewContent = 
            
            `핵심 키워드
${data.keywords.join(", ")}

핵심 포인트
${data.keyPoints.map((point) => `● ${point}`).join("\n")}

복습 질문
${data.questions
    .map((question, index) => `${index + 1}. ${question}`)
    .join("\n")}
            
            `.trim();

            updateMessages("current", (prev) => {
                const updated = [...prev];
                const lastIndex = updated.length - 1;

                updated[lastIndex] = {
                    role: "assistant",
                    content: reviewContent,
                };

                return updated;
            });
        
        } catch (error) {
            console.error("복습 요청 실패:", error);

            updateMessages("current", (prev) => {
                const updated = [...prev];
                const lastIndex = updated.length - 1;

                updated[lastIndex] = {
                    role: "assistant",
                    content: "복습 내용을 불러오는 중 오류가 발생했습니다.",
                };

                return updated;
            });
        } finally {
            setIsLoading(false);
        }
    };

    // 이전 메뉴로 돌아가기 (대화 내역 유지)
    const handleBackToMenu = () => {
        setChatView("menu");
    };

    // 기존 대화 화면으로 돌아가기
    const handleReturnToChat = () => {
        setSearchScope(lastChatScope);
        setSelectedRole(ROLE_FREE);
        setChatView("chat");
    };

    return (
        <div className="ai-assistant">
            {isOpen ? (
                <div className="ai-chat-window">
                    <div className="ai-chat-header">
                        <div className="ai-chat-header-left">
                            {chatView === "chat" && (
                                <button
                                    className="ai-chat-back"
                                    type="button"
                                    onClick={handleBackToMenu}
                                    aria-label="초기 메뉴로 돌아가기"
                                >
                                    <ArrowLeft size={24} />
                                </button>
                            )}

                            <span
                                className={`ai-chat-header-title ${
                                    chatView === "menu" ? "ai-chat-title-menu" : ""
                                }`}
                            >
                                AI 학습 도우미
                            </span>
                        </div>

                        <button
                            className="ai-chat-close"
                            type="button"
                            onClick={() => setIsOpen(false)}
                        >
                            <img src={closeIcon} alt="닫기" />
                        </button>
                    </div>

                    <div className="ai-chat-body">
                        {chatView === "menu" && (
                            <>
                                <div className="ai-chat-title-area">
                                    <img
                                        src={AI_Character}
                                        alt="AI Assistant"
                                        className="ai-chat-small-character"
                                    />

                                    <div className="ai-chat-title-text">
                                        <h2>무엇을 도와드릴까요?</h2>
                                        <p>
                                            {searchScope === "all"
                                                ? "저장된 전체 노트를 검색해서 답변해드려요."
                                                : searchScope === "tools"
                                                ? "노트 조회 및 관리를 도와드려요."
                                                : "현재 보고 있는 노트를 기반으로 답변해드려요."}
                                        </p>
                                    </div>
                                </div>

                                <div className="ai-chat-menu">
                                    {/* Ollama bge-m3 임베딩, PostgreSQL pgvector, RAG, ChatClient */}
                                    <button
                                        type="button"
                                        onClick={() => {
                                            if (isLoading) return;

                                            setSearchScope("all");
                                            setSelectedRole(ROLE_FREE);
                                            setQuestion("");

                                            // 전체 노트 질문의 기존 대화가 있으면 표시
                                            if (messagesByScope.all.length > 0) {
                                                setLastChatScope("all");
                                                setChatView("chat");
                                            }
                                        }}
                                    >
                                        <img src={summaryIcon} alt="전체 노트 질문"/>
                                        <span>전체 노트 질문</span>
                                    </button>

                                    {/* Tool Calling - 내부 도구 호출 */}
                                    <button
                                        type="button"
                                        className="ai-chat-tools-button"
                                        onClick={() => {
                                            if (isLoading) return;

                                            setSearchScope("tools");
                                            setSelectedRole(ROLE_FREE);
                                            setQuestion("");

                                            // 노트 관리의 기존 대화가 있으면 표시
                                            if (messagesByScope.tools.length > 0) {
                                                setLastChatScope("tools");
                                                setChatView("chat");
                                            }
                                        }}
                                    >
                                        <Settings size={30} />
                                        <span>노트 관리</span>
                                    </button>

                                    {/* SystemPromptTemplate, 역할별 프롬프트, ChatClient 스트리밍 */}
                                    <button 
                                        type="button"
                                        onClick={() => {
                                            if (isLoading) return;

                                            setSearchScope("current");
                                            setLastChatScope("current");

                                            if (!noteContent.trim()) {
                                                // 대화 화면으로 전환
                                                setChatView("chat");

                                                // AI 안내 메시지 출력
                                                updateMessages("current", (prev) => [
                                                    ...prev,
                                                    {
                                                        role: "assistant",
                                                        content: "현재 요약할 노트 내용이 없습니다. 노트를 열고 다시 시도해 주세요. 😊"
                                                    }
                                                ]);

                                                return;
                                            }

                                            handleSend(
                                                ROLE_SUMMARY,
                                                "현재 노트의 핵심 내용을 요약해줘.",
                                                "current"
                                            );
                                        }}
                                    >
                                        <img src={summaryIcon} alt="노트 요약"/>
                                        <span>노트 요약</span>
                                    </button>

                                    {/* Structured Output, StudyReviewDto, ChatClient */}
                                    <button 
                                        type="button"
                                        onClick={() => {
                                            handleReviewNote();
                                        }}
                                    >
                                        <img src={questionIcon} alt="복습하기"/>
                                        <span>복습하기</span>
                                    </button>

                                    {hasChatHistory && (
                                        <button
                                            type="button"
                                            onClick={handleReturnToChat}
                                            className="ai-chat-history-button"
                                        >
                                            <History size={30} />
                                            <span>이전 대화로 돌아가기</span>
                                        </button>
                                    )}
                                </div>

                                <img
                                    src={AI_Character_Background}
                                    alt="AI 캐릭터"
                                    className="ai-chat-background-character"
                                />
                            </>
                        )}
                        
                        {chatView === "chat" && messages.length > 0 && (
                            <div className="ai-chat-messages">
                                {messages.map((message, index) => (
                                    <div
                                        key={index}
                                        className={`ai-message ${
                                            message.role === "user"
                                                ? "ai-message-user"
                                                : "ai-message-assistant"     
                                        }`}
                                    >
                                    <div className="ai-message-bubble">
                                        {message.role === "assistant" ? (
                                            message.content ? (
                                                <div className="ai-markdown">
                                                    <ReactMarkdown
                                                        remarkPlugins={[remarkGfm]}
                                                        skipHtml
                                                        disallowedElements={["img"]}
                                                    >
                                                        {message.content}
                                                    </ReactMarkdown>
                                                </div>
                                            ) : (
                                                isLoading ? "답변을 생성하고 있어요..." : ""
                                            )
                                        ) : (
                                            message.content
                                        )}
                                    </div>
                                </div>
                            ))}
                        </div>
                        )}
                    </div>

                    <div className="ai-chat-input">
                        <input
                            type="text"
                            placeholder={
                                searchScope === "all"
                                    ? "전체 노트에 대해 질문해보세요"
                                    : searchScope === "tools"
                                    ? "노트 관리에 대해 질문해보세요"
                                    : "현재 노트에 대해 질문해보세요"
                            }
                            value={question}
                            onChange={(e) => setQuestion(e.target.value)}
                            onKeyDown={(e) => {
                                if (e.key === "Enter") {
                                    handleSend(selectedRole);
                                }
                            }}
                        />

                        <button 
                            type="button"
                            className="ai-chat-send-button"
                            onClick={() => handleSend(selectedRole)}
                            disabled={isLoading}
                        >
                            <img src={enterIcon} alt="전송" />
                        </button>
                    </div>
                </div>
            ) : (
                <button
                    className="ai-character-button"
                    type="button"
                    onClick={() => setIsOpen(true)}
                >
                    <img
                        src={AI_Character}
                        alt="AI Assistant"
                        className="ai-character-default"
                    />
                    <img
                        src={AI_Character_Smile}
                        alt=""
                        className="ai-character-smile"
                    />
                </button>
            )}
        </div>
    );
};

export default AI_Assistant;