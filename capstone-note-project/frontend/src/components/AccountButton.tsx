import { useAuth } from "../contexts/AuthContext";
import { useNavigate } from "react-router-dom";

import "../styles/AccountButton.css";

import personIcon from "../assets/icon/person.png";

function AccountButton() {

    const { loginUser, logout, openLoginModal } = useAuth();
    
    const navigate = useNavigate();

    return (
        <button
            type="button"
            className={`account-button ${!loginUser ? "account-guest" : ""}`}
            onClick={() => {
            if (loginUser) {
                // 로그아웃 및 메인 페이지로 이동                
                logout();
                navigate("/", { replace: true })
            } else {
                openLoginModal()
            }
            }}
        >
            <img
                src={personIcon}
                alt="계정"
                className="account-icon"
            />

            <span>
                {loginUser
                ? `${loginUser.nickname}님`
                : "계정"}
            </span>
        </button>
    );
}

export default AccountButton;