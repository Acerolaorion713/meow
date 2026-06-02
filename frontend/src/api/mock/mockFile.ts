const textCache = new Map<string, string>()
const jsonCache = new Map<string, unknown>()

export async function readMockText(url: string): Promise<string> {
  if (textCache.has(url)) return textCache.get(url)!
  const response = await fetch(url)
  if (!response.ok) {
    throw new Error(`Failed to load mock text: ${url}`)
  }
  const text = await response.text()
  textCache.set(url, text)
  return text
}

export async function readMockJson<T>(url: string): Promise<T> {
  if (jsonCache.has(url)) return jsonCache.get(url) as T
  const response = await fetch(url)
  if (!response.ok) {
    throw new Error(`Failed to load mock json: ${url}`)
  }
  const json = (await response.json()) as T
  jsonCache.set(url, json)
  return json
}

export function clearMockCache(): void {
  textCache.clear()
  jsonCache.clear()
}
