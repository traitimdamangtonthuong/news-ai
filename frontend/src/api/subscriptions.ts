export type SubscribeCategoryRequest = {
  email: string;
  categoryId: number;
  consent: true;
};

type SubscribeCategoryResponse = {
  message?: string;
};

type ApiErrorResponse = {
  message?: string;
};

export async function subscribeToCategory(
  request: SubscribeCategoryRequest,
): Promise<string> {
  const response = await fetch("/api/subscriptions", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(request),
  });

  const body = (await response.json().catch(() => ({}))) as
    | SubscribeCategoryResponse
    | ApiErrorResponse;

  if (!response.ok) {
    throw new Error(
      body.message ?? "Không thể gửi yêu cầu đăng ký. Vui lòng thử lại.",
    );
  }

  return (
    body.message ??
    "Hãy kiểm tra Gmail để xác nhận đăng ký nhận tin mới."
  );
}
