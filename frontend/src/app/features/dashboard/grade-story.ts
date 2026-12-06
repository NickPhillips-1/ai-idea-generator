import { FounderGrade, IdeaGrade } from '../../core/api/lab-api.service';

const FOUNDERS = [
  ['Nick', 'nick'],
  ['Paul', 'paul'],
  ['Zach', 'zach'],
] as const;

export interface GradeLine {
  label: string;
  text: string;
  kind: 'founder' | 'close';
}

export function gradeLines(grade: IdeaGrade): GradeLine[] {
  const lines: GradeLine[] = [];
  let confirmed = 0;
  for (const [name, key] of FOUNDERS) {
    const text = founderText(grade[key]);
    if (text) {
      confirmed += 1;
    }
    lines.push({
      label: name,
      text: text || 'Has not said he wants this.',
      kind: 'founder',
    });
  }
  const together = groupText(grade.forUs?.band, confirmed);
  if (together) {
    lines.push({ label: 'Together', text: together, kind: 'close' });
  }
  if (grade.productMarketFit?.band === 'Insufficient') {
    lines.push({
      label: 'Customers',
      text: 'No customer has asked for it yet.',
      kind: 'close',
    });
  }
  return lines;
}

function founderText(grade: FounderGrade | undefined): string {
  const basis = grade?.basis ?? '';
  if (grade?.band === 'Strong') {
    return 'Wants to build this and is already close to it.';
  }
  if (grade?.band === 'Moderate') {
    if (basis.includes('already close to this') && basis.includes('have not said')) {
      return 'Already close to this, and has not said he wants to build it.';
    }
    return 'Wants to build this, and is not already close to it.';
  }
  if (grade?.band === 'Weak') {
    if (basis.toLowerCase().includes('casual')) {
      return 'Likes this only casually.';
    }
    return 'Has ruled this out.';
  }
  return '';
}

function groupText(band: string | undefined, confirmed: number): string {
  if (band === 'Strong') {
    return 'This is a strong fit.';
  }
  if (band === 'Moderate') {
    return 'This is a partial fit.';
  }
  if (band === 'Weak') {
    return 'This is a weak fit.';
  }
  if (band === 'Insufficient' && confirmed === 1) {
    return 'Only one of you, so it is not a fit for the group yet.';
  }
  return '';
}
