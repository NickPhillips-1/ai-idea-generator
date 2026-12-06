export type ReadingBlock = { kind: 'p'; text: string } | { kind: 'list'; items: string[] };

export function readingBlocks(text: string | null | undefined): ReadingBlock[] {
  if (text == null || text.trim() === '') {
    return [];
  }
  const lines = text.split(/\r\n|\n|\r/);
  if (!lines.some(isIdeaLine)) {
    return [{ kind: 'p', text }];
  }
  const blocks: ReadingBlock[] = [];
  let items: string[] | null = null;
  const flush = () => {
    if (items && items.length > 0) {
      blocks.push({ kind: 'list', items });
    }
    items = null;
  };
  for (const line of lines) {
    const trimmed = line.trim();
    if (trimmed === '') {
      flush();
      continue;
    }
    if (isIdeaLine(line)) {
      const body = trimmed.slice(5).trim();
      if (body === '') {
        continue;
      }
      items ??= [];
      items.push(trimmed);
      continue;
    }
    flush();
    blocks.push({ kind: 'p', text: line });
  }
  flush();
  return blocks;
}

function isIdeaLine(line: string): boolean {
  const trimmed = line.trim();
  return trimmed.length >= 5 && trimmed.slice(0, 5).toLowerCase() === 'idea:';
}

const ABBREVIATION =
  /(?:^|\s)(?:\d+|[A-Za-z](?:\.[A-Za-z])+|[A-Z]|Mr|Mrs|Ms|Dr|Prof|Sr|Jr|vs|etc|Inc|Ltd)\.$/;

/** More than one claim becomes a list. A single claim stays prose. */
export function claimItems(text: string | null | undefined): string[] | null {
  if (text == null || text.trim() === '') {
    return null;
  }
  const items: string[] = [];
  for (const line of text.split(/\r\n|\n|\r/)) {
    const trimmed = line.trim().replace(/^[-*•]\s+/, '');
    if (trimmed === '') {
      continue;
    }
    items.push(...sentences(trimmed));
  }
  return items.length > 1 ? items : null;
}

function sentences(text: string): string[] {
  const parts: string[] = [];
  let start = 0;
  const breakAt = /(?<=[.!?])(['"’”])?\s+(?=[A-Z“"‘']|\d+\.)/g;
  for (const match of text.matchAll(breakAt)) {
    const at = match.index ?? 0;
    const quote = match[1]?.length ?? 0;
    if (ABBREVIATION.test(text.slice(0, at))) {
      continue;
    }
    const piece = text.slice(start, at + quote).trim();
    if (piece !== '') {
      parts.push(piece);
    }
    start = at + match[0].length;
  }
  const tail = text.slice(start).trim();
  if (tail !== '') {
    parts.push(tail);
  }
  return parts.length > 0 ? parts : [text.trim()];
}
