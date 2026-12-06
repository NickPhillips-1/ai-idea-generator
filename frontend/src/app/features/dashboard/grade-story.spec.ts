import { IdeaGrade } from '../../core/api/lab-api.service';
import { gradeLines } from './grade-story';

describe('gradeLines', () => {
  const fit = (band: string, basis = ''): IdeaGrade['nick'] => ({ band, basis, citations: [] });

  it('tells the story of one strong founder', () => {
    const grade: IdeaGrade = {
      idea: 'a home mushroom grow kit',
      nick: fit('Insufficient', 'No confirmed questionnaire answers.'),
      paul: fit(
        'Strong',
        'Paul wants to build this, and a separate answer shows they are already close to it. Skills and time already spent do not count.',
      ),
      zach: fit('Insufficient', 'No confirmed answer shows that Zach wants this or is close to it.'),
      productMarketFit: fit('Insufficient', 'People wanting this is still unknown.'),
      forUs: fit('Insufficient', 'Nick Insufficient, Paul Strong, Zach Insufficient.'),
      market: fit('Insufficient', 'No sourced market structure is on this chat.'),
    };

    expect(gradeLines(grade)).toEqual([
      { label: 'Nick', text: 'Has not said he wants this.', kind: 'founder' },
      { label: 'Paul', text: 'Wants to build this and is already close to it.', kind: 'founder' },
      { label: 'Zach', text: 'Has not said he wants this.', kind: 'founder' },
      { label: 'Together', text: 'Only one of you, so it is not a fit for the group yet.', kind: 'close' },
      { label: 'Customers', text: 'No customer has asked for it yet.', kind: 'close' },
    ]);
  });

  it('keeps a want apart from being close, and a casual pull apart from a firm boundary', () => {
    const wanted: IdeaGrade = {
      nick: fit('Moderate', 'Nick wants to build this. No answer shows they are already close to it, so this stays Moderate.'),
      paul: fit('Moderate', 'Paul is already close to this. They have not said they want to build it, so this stays Moderate.'),
      zach: fit('Weak', 'Zach rated this as casual, and did not also say they want to build it.'),
      forUs: fit('Weak'),
      productMarketFit: fit('Strong'),
    };
    const ruledOut: IdeaGrade = {
      nick: fit('Weak', "A firm boundary in Nick's questionnaire covers this."),
      paul: fit('Insufficient'),
      zach: fit('Insufficient'),
      forUs: fit('Weak'),
      productMarketFit: fit('Insufficient'),
    };

    expect(gradeLines(wanted)).toEqual([
      { label: 'Nick', text: 'Wants to build this, and is not already close to it.', kind: 'founder' },
      { label: 'Paul', text: 'Already close to this, and has not said he wants to build it.', kind: 'founder' },
      { label: 'Zach', text: 'Likes this only casually.', kind: 'founder' },
      { label: 'Together', text: 'This is a weak fit.', kind: 'close' },
    ]);
    expect(gradeLines(ruledOut)).toEqual([
      { label: 'Nick', text: 'Has ruled this out.', kind: 'founder' },
      { label: 'Paul', text: 'Has not said he wants this.', kind: 'founder' },
      { label: 'Zach', text: 'Has not said he wants this.', kind: 'founder' },
      { label: 'Together', text: 'This is a weak fit.', kind: 'close' },
      { label: 'Customers', text: 'No customer has asked for it yet.', kind: 'close' },
    ]);
  });

  it('says when everyone is quiet, and when the group fit is strong', () => {
    expect(
      gradeLines({
        nick: fit('Insufficient'),
        paul: fit('Insufficient'),
        zach: fit('Insufficient'),
        forUs: fit('Insufficient'),
        productMarketFit: fit('Insufficient'),
      }),
    ).toEqual([
      { label: 'Nick', text: 'Has not said he wants this.', kind: 'founder' },
      { label: 'Paul', text: 'Has not said he wants this.', kind: 'founder' },
      { label: 'Zach', text: 'Has not said he wants this.', kind: 'founder' },
      { label: 'Customers', text: 'No customer has asked for it yet.', kind: 'close' },
    ]);

    expect(
      gradeLines({
        nick: fit('Strong'),
        paul: fit('Strong'),
        zach: fit('Moderate', 'Zach wants to build this. No answer shows they are already close to it, so this stays Moderate.'),
        forUs: fit('Strong'),
        productMarketFit: fit('Moderate'),
      }),
    ).toEqual([
      { label: 'Nick', text: 'Wants to build this and is already close to it.', kind: 'founder' },
      { label: 'Paul', text: 'Wants to build this and is already close to it.', kind: 'founder' },
      { label: 'Zach', text: 'Wants to build this, and is not already close to it.', kind: 'founder' },
      { label: 'Together', text: 'This is a strong fit.', kind: 'close' },
    ]);

    expect(
      gradeLines({
        nick: fit('Strong'),
        paul: fit('Moderate', 'Paul wants to build this. No answer shows they are already close to it, so this stays Moderate.'),
        zach: fit('Insufficient'),
        forUs: fit('Moderate'),
        productMarketFit: fit('Insufficient'),
      }),
    ).toEqual([
      { label: 'Nick', text: 'Wants to build this and is already close to it.', kind: 'founder' },
      { label: 'Paul', text: 'Wants to build this, and is not already close to it.', kind: 'founder' },
      { label: 'Zach', text: 'Has not said he wants this.', kind: 'founder' },
      { label: 'Together', text: 'This is a partial fit.', kind: 'close' },
      { label: 'Customers', text: 'No customer has asked for it yet.', kind: 'close' },
    ]);
  });
});
