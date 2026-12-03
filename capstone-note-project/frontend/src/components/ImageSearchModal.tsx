// 이미지 임베딩 및 유사 이미지 검색

import { useEffect, useRef, useState } from "react";
import { useNavigate } from "react-router-dom";
import { useAuth } from "../contexts/AuthContext";
import { api } from "../api/api";
import "../styles/ImageSearchModal.css";

type ImageSearchResult = {
    noteId: number;
    ownerId: number;
    title: string;
    pageId: number;
    imageUrl: string;
    similarity: number;
};

type Props = {
    onClose: () => void;
};

export default function ImageSearchModal({ onClose }: Props) {
    const fileInputRef = useRef<HTMLInputElement>(null);

    const [selectedFile, setSelectedFile] = useState<File | null>(null);
    const [previewUrl, setPreviewUrl] = useState<string | null>(null);
    const [results, setResults] = useState<ImageSearchResult[]>([]);
    const [loading, setLoading] = useState(false);
    const [searched, setSearched] = useState(false);
    const [error, setError] = useState("");

    const navigate = useNavigate();

    const { loginUser } = useAuth();

    // 이미지 검색 모달이 열려 있는 동안 배경 스크롤 방지
    useEffect(() => {
        const previousOverflow = document.body.style.overflow;

        document.body.style.overflow = "hidden";

        return () => {
            document.body.style.overflow = previousOverflow;
        };
    }, []);

    const handleSelectFile = (file?: File) => {
        if (!file) return;

        if (!file.type.startsWith("image/")) {
            setError("이미지 파일만 선택할 수 있습니다.");
            return;
        }

        if (file.size > 10 * 1024 * 1024) {
            setError("10MB 이하의 이미지를 선택해 주세요.");
            return;
        }

        if (previewUrl) URL.revokeObjectURL(previewUrl);

        setSelectedFile(file);
        setPreviewUrl(URL.createObjectURL(file));
        setResults([]);
        setSearched(false);
        setError("");
    };

    const handleSearch = async () => {
        if (!selectedFile || loading) return;

        const formData = new FormData();
        formData.append("file", selectedFile);

        setLoading(true);
        setError("");
        setResults([]);
        setSearched(false);

        try {
            const response = await api.post<ImageSearchResult[]>(
                "/api/images/search",
                formData
            );

            setResults(response.data);
            setSearched(true);
        } catch (err) {
            console.error("이미지 검색 실패:", err);
            setError("이미지 검색에 실패했습니다.");
        } finally {
            setLoading(false);
        }
    };

    const handleClose = () => {
        if (previewUrl) URL.revokeObjectURL(previewUrl);
        onClose();
    };

    // 이미지 검색 결과 클릭 시 노트 뷰어로 이동
    const handleOpenNote = (result: ImageSearchResult) => {
        if (!loginUser) {
            alert("로그인이 필요합니다.");
            return;
        }

        // 모달 닫기
        handleClose();

        // 검색된 이미지가 포함된 페이지 ID 전달
        const navigationState = {
            targetPageId: result.pageId,
        };

        // 본인이 작성한 노트
        if (result.ownerId === loginUser.id) {
            navigate(`/notes/${result.noteId}`, {
                state: navigationState,
            });
        } else {
            // 다른 사용자가 작성한 노트
            navigate(`/friend/${result.ownerId}/notes/${result.noteId}`, {
                state: navigationState,
            });
        }
    };

    return (
        <div
            className="image-search-backdrop"
            onClick={handleClose}
        >
            <div
                className="image-search-modal"
                role="dialog"
                aria-modal="true"
                aria-label="이미지로 노트 검색"
                onClick={(e) => e.stopPropagation()}
            >
                <div className="image-search-header">
                    <h2>이미지로 노트 검색</h2>
                    <button type="button" onClick={handleClose}>
                        x
                    </button>
                </div>

                <input
                    ref={fileInputRef}
                    type="file"
                    accept="image/*"
                    hidden
                    onChange={(e) => {
                        handleSelectFile(e.target.files?.[0]);
                        e.target.value = "";
                    }}
                />

                <div className="image-search-upload">
                    {previewUrl ? (
                        <img
                            src={previewUrl}
                            alt="선택한 검색 이미지"
                            className="image-search-preview"
                        />
                    ) : (
                        <p>검색할 이미지를 선택하세요.</p>
                    )}

                    <button
                        type="button"
                        onClick={() => fileInputRef.current?.click()}
                    >
                        이미지 선택
                    </button>
                </div>

                <button
                    type="button"
                    className="image-search-submit"
                    disabled={!selectedFile || loading}
                    onClick={handleSearch}
                >
                    {loading ? "검색 중..." : "검색하기"}
                </button>

                {error && <p className="image-search-error">{error}</p>}

                {searched && (
                    <div className="image-search-results">
                        <h3>검색 결과 ({results.length})</h3>

                        {results.length === 0 ? (
                            <p>검색 가능한 노트를 찾지 못했습니다.</p>
                        ) : (
                            results.map((result) => (
                                <button
                                    key={result.noteId}
                                    type="button"
                                    className="image-search-result"
                                    onClick={() => handleOpenNote(result)}
                                >
                                    <img
                                        src={result.imageUrl}
                                        alt="유사 이미지"
                                    />

                                    <div className="image-search-result-info">
                                        <strong>{result.title}</strong>

                                        <p>노트 ID: {result.noteId}</p>

                                        <p>
                                            유사도 점수: {result.similarity.toFixed(4)}
                                        </p>
                                    </div>

                                    <span className="image-search-result-arrow">
                                        ›
                                    </span>
                                </button>
                            ))
                        )}
                    </div>
                )}
            </div>
        </div>
    );
}