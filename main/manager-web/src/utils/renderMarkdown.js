function escapeHtml(value) {
  return String(value)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;')
}

function renderInline(value) {
  return escapeHtml(value)
    .replace(/`([^`]+)`/g, '<code>$1</code>')
    .replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>')
    .replace(/__([^_]+)__/g, '<strong>$1</strong>')
    .replace(/\[([^\]]+)\]\((https?:\/\/[^\s)]+)\)/g, '<a href="$2" target="_blank" rel="noopener noreferrer">$1</a>')
}

/**
 * 把模型回复转成可展示的 HTML。先转义原文，再识别常见 Markdown，
 * 避免回答里的标签被当成页面代码执行。
 */
export function renderMarkdown(value) {
  if (value == null || String(value).trim() === '') {
    return ''
  }

  const lines = String(value).replace(/\r\n/g, '\n').split('\n')
  const html = []
  let paragraph = []
  const listStack = []

  const closeParagraph = () => {
    if (!paragraph.length) return
    html.push(`<p>${paragraph.map((line) => renderInline(line)).join('<br>')}</p>`)
    paragraph = []
  }

  const closeOneList = () => {
    const list = listStack.pop()
    if (!list) return
    if (list.liOpen) html.push('</li>')
    html.push(`</${list.type}>`)
  }

  const closeLists = () => {
    while (listStack.length) closeOneList()
  }

  const addListItem = (type, indent, text) => {
    closeParagraph()
    while (listStack.length && indent < listStack[listStack.length - 1].indent) {
      closeOneList()
    }
    let current = listStack[listStack.length - 1]
    if (current && indent === current.indent && type !== current.type) {
      closeOneList()
      current = null
    }
    if (!current || indent !== current.indent) {
      html.push(`<${type}>`)
      listStack.push({ type, indent, liOpen: false })
    }
    current = listStack[listStack.length - 1]
    if (current.liOpen) html.push('</li>')
    html.push(`<li>${renderInline(text)}`)
    current.liOpen = true
  }

  let index = 0
  while (index < lines.length) {
    const rawLine = lines[index]
    if (rawLine.trim().startsWith('```')) {
      closeParagraph()
      closeLists()
      const code = []
      index += 1
      while (index < lines.length && !lines[index].trim().startsWith('```')) {
        code.push(lines[index])
        index += 1
      }
      html.push(`<pre><code>${escapeHtml(code.join('\n'))}</code></pre>`)
      index += 1
      continue
    }

    const normalized = rawLine.replace(/\t/g, '  ')
    const line = normalized.trim()
    if (!line) {
      closeParagraph()
      closeLists()
      index += 1
      continue
    }

    const heading = line.match(/^(#{1,6})\s+(.+)$/)
    if (heading) {
      closeParagraph()
      closeLists()
      const level = Math.min(heading[1].length, 4)
      html.push(`<h${level}>${renderInline(heading[2])}</h${level}>`)
      index += 1
      continue
    }

    if (line.startsWith('> ')) {
      closeParagraph()
      closeLists()
      html.push(`<blockquote><p>${renderInline(line.slice(2))}</p></blockquote>`)
      index += 1
      continue
    }

    const indent = normalized.match(/^ */)[0].length
    const listContent = normalized.slice(indent)
    const unordered = listContent.match(/^[-*+]\s+(.+)$/)
    if (unordered) {
      addListItem('ul', indent, unordered[1])
      index += 1
      continue
    }

    const ordered = listContent.match(/^\d+\.\s+(.+)$/)
    if (ordered) {
      addListItem('ol', indent, ordered[1])
      index += 1
      continue
    }

    closeLists()
    paragraph.push(line)
    index += 1
  }

  closeParagraph()
  closeLists()
  return html.join('')
}
