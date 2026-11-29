import { useState, type FormEvent } from "react";
import { subscribeToCategory } from "../api/subscriptions";

interface CategorySubscribeFormProps {
  categoryId: number | null;
  categoryName?: string;
}

export function CategorySubscribeForm({
  categoryId,
  categoryName,
}: CategorySubscribeFormProps) {
  const [email, setEmail] = useState("");
  const [consent, setConsent] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [feedback, setFeedback] = useState<{
    categoryId: number;
    text: string;
    isError: boolean;
  } | null>(null);

  if (!categoryId) {
    return null;
  }

  const handleSubmit = async (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    if (!email.trim() || !consent) return;

    setSubmitting(true);
    setFeedback(null);

    try {
      const message = await subscribeToCategory({
        email: email.trim(),
        categoryId,
        consent: true,
      });

      setFeedback({
        categoryId,
        text: message,
        isError: false,
      });
      setEmail("");
      setConsent(false);
    } catch (error) {
      setFeedback({
        categoryId,
        text:
          error instanceof Error
            ? error.message
            : "Không thể kết nối tới máy chủ News AI.",
        isError: true,
      });
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <section className="email-subscribe" aria-label="Đăng ký nhận tin theo chuyên mục">
      <div className="email-subscribe-icon" aria-hidden="true">
        <svg viewBox="0 0 24 24">
          <path d="M20 4H4a2 2 0 0 0-2 2v12a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2V6a2 2 0 0 0-2-2Zm0 4-8 5-8-5V6l8 5 8-5v2Z" />
        </svg>
      </div>
      <div className="email-subscribe-content">
        <h2>Nhận tin mới qua Gmail</h2>
        <p>
          Theo dõi <strong>{categoryName ?? "chuyên mục này"}</strong> và nhận email khi có bài
          viết mới.
        </p>
      </div>
      <form className="email-subscribe-form" onSubmit={handleSubmit}>
        <input
          aria-label="Địa chỉ Gmail"
          type="email"
          required
          value={email}
          onChange={(e) => setEmail(e.target.value)}
          placeholder="Nhập địa chỉ Gmail của bạn..."
          disabled={submitting}
        />
        <button
          type="submit"
          disabled={submitting || !consent}
        >
          {submitting ? 'Đang gửi...' : 'Đăng ký'}
        </button>
      </form>

      <label className="email-subscribe-consent">
        <input
          type="checkbox"
          checked={consent}
          onChange={(e) => setConsent(e.target.checked)}
          disabled={submitting}
        />
        <span>Tôi đồng ý nhận email khi News AI có bài viết mới trong chuyên mục này.</span>
      </label>

      {feedback?.categoryId === categoryId && (
        <p className={feedback.isError ? "email-subscribe-status is-error" : "email-subscribe-status"} role="status">
          {feedback.text}
        </p>
      )}
    </section>
  );
}
