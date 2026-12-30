/**
 * Whether the server refused a request for lack of permission. `answer` is the response or
 * the rejection: `@RequiresPermission` answers HTTP 200 with code 403, Spring Security HTTP 403.
 */
export function isForbidden(answer) {
  return (answer.response?.status ?? answer.data?.code) === 403
}
