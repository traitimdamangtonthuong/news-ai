import { useEffect, useState, type FormEvent } from 'react';
import { subscribeToCategory } from "../api/subscriptions";

interface CategorySubscribeFormProps {
  categoryId: number | null;
  categoryName?: string;
}

export function CategorySubscribeForm({
  categoryId,
  categoryName,
}: CategorySubscribeFormProps) {
  const [email, setEmail] = useState('');
  const [consent, setConsent] = useState(false);
  const [submitting, setSubmitting] = useState(false);
  const [feedback, setFeedback] = useState<{ text: string; isError: boolean } | null>(null);

  useEffect(() => {
    setFeedback(null);
  }, [categoryId]);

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
        text: message,
        isError: false,
      });
      setEmail('');
      setConsent(false);
    } catch (error) {
      setFeedback({
        text:
          error instanceof Error
            ? error.message
            : 'Không thể kết nối tới máy chủ News AI.',
        isError: true,
      });
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <section
      aria-label="Đăng ký nhận tin theo chuyên mục"
      style={{
        padding: '14px 18px',
        marginBottom: '20px',
        borderRadius: '10px',
        backgroundColor: '#f8fafc',
        border: '1px solid #e2e8f0',
      }}
    >
      <div style={{ fontSize: '15px', fontWeight: 600, color: '#0f172a', marginBottom: '10px' }}>
        Nhận tin mới thuộc chuyên mục {categoryName || 'này'}
      </div>

      <form
        onSubmit={handleSubmit}
        style={{ display: 'flex', gap: '8px', flexWrap: 'wrap', alignItems: 'center' }}
      >
        <input
          type="email"
          required
          value={email}
          onChange={(e) => setEmail(e.target.value)}
          placeholder="Nhập địa chỉ Gmail của bạn..."
          disabled={submitting}
          style={{
            flex: '1 1 240px',
            maxWidth: '340px',
            padding: '8px 12px',
            borderRadius: '6px',
            border: '1px solid #cbd5e1',
            fontSize: '14px',
          }}
        />
        <button
          type="submit"
          disabled={submitting || !consent}
          style={{
            padding: '8px 16px',
            borderRadius: '6px',
            border: 'none',
            backgroundColor: submitting || !consent ? '#94a3b8' : '#2563eb',
            color: '#ffffff',
            fontSize: '14px',
            fontWeight: 600,
            cursor: submitting || !consent ? 'not-allowed' : 'pointer',
          }}
        >
          {submitting ? 'Đang gửi...' : 'Đăng ký'}
        </button>
      </form>

      <label
        style={{
          display: 'flex',
          alignItems: 'center',
          gap: '8px',
          marginTop: '10px',
          fontSize: '13px',
          color: '#475569',
          cursor: 'pointer',
        }}
      >
        <input
          type="checkbox"
          checked={consent}
          onChange={(e) => setConsent(e.target.checked)}
          disabled={submitting}
        />
        <span>Tôi đồng ý nhận email khi News AI có bài viết mới trong chuyên mục này.</span>
      </label>

      {feedback && (
        <p
          role="status"
          style={{
            marginTop: '10px',
            marginBottom: 0,
            fontSize: '13px',
            fontWeight: 500,
            color: feedback.isError ? '#dc2626' : '#16a34a',
          }}
        >
          {feedback.text}
        </p>
      )}
    </section>
  );
}
