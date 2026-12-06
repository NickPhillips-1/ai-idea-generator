import { claimItems, readingBlocks } from './reading-blocks';

describe('readingBlocks', () => {
  it('groups consecutive idea lines and keeps the prefix', () => {
    expect(readingBlocks('Idea: one\nIdea: two')).toEqual([
      { kind: 'list', items: ['Idea: one', 'Idea: two'] },
    ]);
    expect(readingBlocks('Idea: one\r\nIdea: two')).toEqual([
      { kind: 'list', items: ['Idea: one', 'Idea: two'] },
    ]);
    expect(readingBlocks('idea:foo')).toEqual([{ kind: 'list', items: ['idea:foo'] }]);
  });

  it('skips an idea line with an empty body', () => {
    expect(readingBlocks('Idea:\nIdea: two')).toEqual([{ kind: 'list', items: ['Idea: two'] }]);
    expect(readingBlocks('Idea:')).toEqual([]);
    expect(readingBlocks('   ')).toEqual([]);
    expect(readingBlocks(null)).toEqual([]);
    expect(readingBlocks(undefined)).toEqual([]);
  });

  it('keeps prose around idea lines as its own paragraphs', () => {
    expect(readingBlocks('Before\nIdea: one\nIdea: two\nAfter')).toEqual([
      { kind: 'p', text: 'Before' },
      { kind: 'list', items: ['Idea: one', 'Idea: two'] },
      { kind: 'p', text: 'After' },
    ]);
  });

  it('leaves a field with no idea lines as one paragraph', () => {
    expect(readingBlocks('A test idea.')).toEqual([{ kind: 'p', text: 'A test idea.' }]);
    expect(readingBlocks('- a quote')).toEqual([{ kind: 'p', text: '- a quote' }]);
  });
});

describe('claimItems', () => {
  it('keeps a single claim as prose', () => {
    expect(claimItems('A test idea.')).toBeNull();
    expect(claimItems('The founder wrote Test.')).toBeNull();
    expect(claimItems('- Paul cooks.')).toBeNull();
    expect(claimItems(null)).toBeNull();
    expect(claimItems(undefined)).toBeNull();
    expect(claimItems('   ')).toBeNull();
  });

  it('splits sentences, founder paragraphs, and written bullets', () => {
    expect(claimItems('Paul cooks to gain weight. He wants to start small.')).toEqual([
      'Paul cooks to gain weight.',
      'He wants to start small.',
    ]);
    expect(
      claimItems(
        "Step 1 Q5: 'I still love any kind of game and competition.' Q19: wants transferable life skills.",
      ),
    ).toEqual([
      "Step 1 Q5: 'I still love any kind of game and competition.'",
      'Q19: wants transferable life skills.',
    ]);
    expect(
      claimItems("proposing '1 app to manage them all.' Q6 identifies video game creation."),
    ).toEqual(["proposing '1 app to manage them all.'", 'Q6 identifies video game creation.']);
    expect(claimItems("Paul's draft is unconfirmed. It describes shops.")).toEqual([
      "Paul's draft is unconfirmed.",
      'It describes shops.',
    ]);
    expect(claimItems('The U.S. Census lists firms. California is next.')).toEqual([
      'The U.S. Census lists firms.',
      'California is next.',
    ]);
    expect(claimItems('Mr. Paul cooks. He lifts.')).toEqual(['Mr. Paul cooks.', 'He lifts.']);
    expect(claimItems('1. Paul cooks. 2. Nick codes.')).toEqual(['1. Paul cooks.', '2. Nick codes.']);
    expect(claimItems('Paul cooks.\n\nNick codes.')).toEqual(['Paul cooks.', 'Nick codes.']);
    expect(claimItems('- Paul cooks.\n- Nick codes. He ships.')).toEqual([
      'Paul cooks.',
      'Nick codes.',
      'He ships.',
    ]);
  });
});
