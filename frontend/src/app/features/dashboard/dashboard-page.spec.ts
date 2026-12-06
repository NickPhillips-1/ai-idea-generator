import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Observable, Subject, of, throwError } from 'rxjs';
import { GradedReading, GradedTurn, LabApi, Schemas } from '../../core/api/lab-api.service';
import { SessionApi } from '../../core/api/session-api.service';
import { DashboardPage } from './dashboard-page';

function turn(prompt: string, factualSummary = 'A test idea.'): GradedTurn {
  return {
    prompt,
    createdAt: '2026-11-23T18:00:00Z',
    factualSummary,
    supportingEvidence: 'The founder wrote Test.',
    aiInterpretation: 'This is not evidence of demand.',
    unknowns: 'No customer interviews.',
  };
}

function chat(
  prompt: string,
  factualSummary = 'A test idea.',
  id = 'chat-1',
): GradedReading {
  return {
    id,
    prompt,
    createdAt: '2026-11-23T18:00:00Z',
    turns: [turn(prompt, factualSummary)],
  };
}

describe('DashboardPage', () => {
  let fixture: ComponentFixture<DashboardPage>;
  let research: (prompt: string) => Observable<GradedReading>;
  let continueChat: (id: string, prompt: string) => Observable<GradedReading>;
  let chatPage: Schemas['IdeaChatPage'];
  let listIdeas: () => Observable<Schemas['IdeaChatPage']>;
  let openIdea: (id: string) => Observable<GradedReading>;
  let removeIdea: (id: string) => Observable<void>;
  const prompts: string[] = [];
  const sentModels: Array<string | undefined> = [];
  const continued: string[] = [];
  const removed: string[] = [];
  const reading = chat('Test');

  beforeEach(async () => {
    chatPage = { items: [] };
    listIdeas = () => of(chatPage);
    openIdea = () => of(reading);
    removed.length = 0;
    removeIdea = (id: string) => {
      removed.push(id);
      return of(undefined);
    };
    continued.length = 0;
    continueChat = () => {
      throw new Error('A follow-up was not expected.');
    };
    research = (prompt: string) => {
      prompts.push(prompt);
      return of(reading);
    };
    await TestBed.configureTestingModule({
      imports: [DashboardPage],
      providers: [
        {
          provide: SessionApi,
          useValue: { current: () => of({ name: 'nick' }) },
        },
        {
          provide: LabApi,
          useValue: {
            findings: () => of({ items: [] }),
            ideas: () => listIdeas(),
            idea: (id: string) => openIdea(id),
            deleteIdea: (id: string) => removeIdea(id),
            researchIdea: (prompt: string, model?: string) => {
              sentModels.push(model);
              return research(prompt);
            },
            continueIdea: (id: string, prompt: string, model?: string) => {
              sentModels.push(model);
              return continueChat(id, prompt);
            },
            model: () =>
              of({
                model: 'gpt-6.2-astra',
                models: [
                  'gpt-6.2-astra',
                  'gpt-6.2-sol',
                  'gpt-6.1-sol',
                  'gpt-6.1-terra',
                  'gpt-6-astra',
                  'gpt-6-sol',
                  'gpt-6-luna',
                  'gpt-5.6-sol',
                ],
              }),
          },
        },
      ],
    }).compileComponents();
    prompts.length = 0;
    sentModels.length = 0;
    localStorage.setItem('founders-theme', 'light');
    localStorage.removeItem('founders-sidebar-width');
    fixture = TestBed.createComponent(DashboardPage);
    fixture.detectChanges();
  });

  afterEach(() => {
    localStorage.removeItem('founders-theme');
    localStorage.removeItem('founders-sidebar-width');
    delete document.documentElement.dataset['theme'];
  });

  it('shows the model in the composer', () => {
    const root = fixture.nativeElement as HTMLElement;
    const button = root.querySelector('button.model') as HTMLButtonElement;
    expect(button.getAttribute('aria-label')).toBe('Model GPT-6.2 Astra');
    expect(button.textContent).toContain('GPT-6.2 Astra');
    button.click();
    fixture.detectChanges();
    expect(
      [...root.querySelectorAll('.model-family')].map((node) => node.textContent?.trim()),
    ).toEqual(['GPT-6.2', 'GPT-6.2', 'GPT-6.1', 'GPT-6.1', 'GPT-6', 'GPT-6', 'GPT-6', 'GPT-5.6']);
    expect(
      [...root.querySelectorAll('.model-name')].map((node) => node.textContent?.trim()),
    ).toEqual(['Astra', 'Sol', 'Sol', 'Terra', 'Astra', 'Sol', 'Luna', 'Sol']);
    const terra = root.querySelector('[aria-label="GPT-6.1 Terra"]') as HTMLElement;
    expect(terra.querySelector('.model-family')?.textContent?.trim()).toBe('GPT-6.1');
    expect(terra.querySelector('.model-name')?.textContent?.trim()).toBe('Terra');
    expect(
      [...root.querySelectorAll('[role="option"]')].map((option) => option.getAttribute('aria-label')),
    ).toEqual([
      'GPT-6.2 Astra',
      'GPT-6.2 Sol',
      'GPT-6.1 Sol',
      'GPT-6.1 Terra',
      'GPT-6 Astra',
      'GPT-6 Sol',
      'GPT-6 Luna',
      'GPT-5.6 Sol',
    ]);
  });

  it('keeps a model change in the composer until the next send', () => {
    const root = fixture.nativeElement as HTMLElement;
    (root.querySelector('button.model') as HTMLButtonElement).click();
    fixture.detectChanges();
    (root.querySelector('[aria-label="GPT-6.2 Sol"]') as HTMLButtonElement).click();
    fixture.detectChanges();

    expect(prompts).toEqual([]);
    expect(sentModels).toEqual([]);

    const field = root.querySelector('textarea') as HTMLTextAreaElement;
    field.value = 'hey test';
    field.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    (root.querySelector('[aria-label="Send"]') as HTMLButtonElement).click();
    fixture.detectChanges();

    expect(prompts).toEqual(['hey test']);
    expect(sentModels).toEqual(['gpt-6.2-sol']);
  });

  it('sends a follow-up with a different model and keeps both labels', () => {
    research = (prompt: string) =>
      of({
        ...chat(prompt, 'First reading.', 'chat-1'),
        turns: [{ ...turn(prompt, 'First reading.'), model: 'gpt-6.2-astra' }],
      });
    continueChat = (id: string, prompt: string) =>
      of({
        id,
        prompt: 'hey test',
        createdAt: '2026-11-23T18:00:00Z',
        turns: [
          { ...turn('hey test', 'First reading.'), model: 'gpt-6.2-astra' },
          { ...turn(prompt, 'Second reading.'), model: 'gpt-6.2-sol' },
        ],
      });

    const root = fixture.nativeElement as HTMLElement;
    const field = () => root.querySelector('textarea') as HTMLTextAreaElement;
    const modelButton = () => root.querySelector('button.model') as HTMLButtonElement;
    const send = () => root.querySelector('[aria-label="Send"]') as HTMLButtonElement;
    const labels = () =>
      [...root.querySelectorAll('.turn-model')].map((node) =>
        node.textContent?.replace(/\s+/g, ' ').trim(),
      );

    field().value = 'hey test';
    field().dispatchEvent(new Event('input'));
    fixture.detectChanges();
    send().click();
    fixture.detectChanges();

    modelButton().click();
    fixture.detectChanges();
    (root.querySelector('[aria-label="GPT-6.2 Sol"]') as HTMLButtonElement).click();
    fixture.detectChanges();
    field().value = 'testing again';
    field().dispatchEvent(new Event('input'));
    fixture.detectChanges();
    send().click();
    fixture.detectChanges();

    expect(sentModels).toEqual(['gpt-6.2-astra', 'gpt-6.2-sol']);
    expect(labels()).toEqual(['Model GPT-6.2 Astra', 'Model GPT-6.2 Sol']);
    expect(root.querySelector('.reading h2')?.textContent?.trim()).toBe('Factual summary');
    expect(modelButton().getAttribute('aria-label')).toBe('Model GPT-6.2 Sol');
  });

  it('shows each grade as the idea name and one line per person', () => {
    research = () =>
      of({
        ...chat('mushrooms'),
        turns: [
          {
            ...turn('mushrooms'),
            grades: [
              {
                idea: 'A home mushroom grow kit',
                nick: { band: 'Insufficient', basis: 'No confirmed questionnaire answers.', citations: ['Nick Q21: agents'] },
                paul: {
                  band: 'Strong',
                  basis:
                    'Paul wants to build this, and a separate answer shows they are already close to it. Skills and time already spent do not count.',
                  citations: ['Paul Q2: Mushrooms'],
                },
                zach: { band: 'Insufficient', basis: 'No confirmed questionnaire answers.', citations: [] },
                productMarketFit: {
                  band: 'Insufficient',
                  basis: 'People wanting this is still unknown.',
                  citations: [],
                },
                forUs: {
                  band: 'Insufficient',
                  basis: 'Nick Insufficient, Paul Strong, Zach Insufficient.',
                  citations: ['Paul Q2: Mushrooms'],
                },
                market: {
                  band: 'Insufficient',
                  basis: 'No sourced market structure is on this chat.',
                  citations: [],
                },
              },
            ],
          },
        ],
      });
    const root = fixture.nativeElement as HTMLElement;
    const field = root.querySelector('textarea') as HTMLTextAreaElement;
    field.value = 'mushrooms';
    field.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    (root.querySelector('[aria-label="Send"]') as HTMLButtonElement).click();
    fixture.detectChanges();

    const text = root.textContent ?? '';
    const grade = root.querySelector('.grade');
    expect(grade?.querySelector('.grade-name')?.textContent?.trim()).toBe('A home mushroom grow kit');
    expect(
      [...(grade?.querySelectorAll('.grade-line') ?? [])].map((row) => ({
        label: row.querySelector('dt')?.textContent?.trim(),
        text: row.querySelector('dd')?.textContent?.trim(),
      })),
    ).toEqual([
      { label: 'Nick', text: 'Has not said he wants this.' },
      { label: 'Paul', text: 'Wants to build this and is already close to it.' },
      { label: 'Zach', text: 'Has not said he wants this.' },
      { label: 'Together', text: 'Only one of you, so it is not a fit for the group yet.' },
      { label: 'Customers', text: 'No customer has asked for it yet.' },
    ]);
    expect(text).not.toContain('Paul: Strong');
    expect(text).not.toContain('Paul Q2: Mushrooms');
    expect(text).not.toContain('Product-market fit:');
    expect(text).not.toContain('For us:');
    expect(text).not.toContain('Market:');
    expect(root.querySelector('.grades')).toBeNull();
    expect(root.querySelector('[role="progressbar"]')).toBeNull();
    expect(root.querySelector('.grade-bar')).toBeNull();
  });

  it('omits a blank model from the send', () => {
    const page = fixture.componentInstance as unknown as {
      model: { set: (value: string) => void };
    };
    page.model.set('');
    fixture.detectChanges();

    const root = fixture.nativeElement as HTMLElement;
    const field = root.querySelector('textarea') as HTMLTextAreaElement;
    field.value = 'Test';
    field.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    (root.querySelector('[aria-label="Send"]') as HTMLButtonElement).click();
    fixture.detectChanges();

    expect(sentModels).toEqual([undefined]);
  });

  it('rotates example ideas while the search is empty', () => {
    const hints = ['ZMS', "Zach's Meats", 'Ironman what', 'mushrooms'];
    const hint = () => fixture.nativeElement.querySelector('.rotating') as HTMLElement;

    expect(hint().textContent?.trim()).toBe(hints[0]);

    for (let index = 1; index < hints.length; index += 1) {
      hint().dispatchEvent(new Event('animationiteration'));
      fixture.detectChanges();
      expect(hint().textContent?.trim()).toBe(hints[index]);
    }

    hint().dispatchEvent(new Event('animationiteration'));
    fixture.detectChanges();
    expect(hint().textContent?.trim()).toBe(hints[0]);
  });

  it('shows the text cursor when the composer is focused', () => {
    const root = fixture.nativeElement as HTMLElement;
    const field = root.querySelector('textarea') as HTMLTextAreaElement;
    const hint = root.querySelector('.rotating') as HTMLElement;

    field.focus();
    fixture.detectChanges();

    expect(document.activeElement).toBe(field);
    expect(getComputedStyle(hint).visibility).toBe('hidden');
    expect(getComputedStyle(field).cursor).toBe('text');
    const caret = getComputedStyle(field).caretColor;
    expect(caret === 'transparent' || caret === 'rgba(0, 0, 0, 0)').toBe(false);
  });

  it('sends the idea when the arrow is clicked', () => {
    const root = fixture.nativeElement as HTMLElement;
    const send = () => root.querySelector('[aria-label="Send"]') as HTMLButtonElement;
    expect(send().disabled).toBe(true);

    const field = root.querySelector('textarea') as HTMLTextAreaElement;
    field.value = '  Test  ';
    field.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    expect(send().disabled).toBe(false);
    send().click();
    fixture.detectChanges();

    expect(prompts).toEqual(['Test']);
    expect(root.querySelector('.home')?.classList.contains('has-thread')).toBe(true);
    expect(root.querySelector('.thread')).not.toBeNull();
    expect(root.querySelector('.user-turn')?.textContent?.trim()).toBe('Test');
    expect(root.querySelector('.thread .layer')).toBeNull();
    expect((root.querySelector('textarea') as HTMLTextAreaElement).value).toBe('');
    expect(root.textContent).toContain('A test idea.');
    expect(root.textContent).toContain('This is not evidence of demand.');
    expect(root.querySelector('.reading ul')).toBeNull();
  });

  it('renders a multi-claim summary, its evidence, and unknowns as bullets', () => {
    research = () =>
      of({
        ...chat('mushrooms'),
        turns: [
          {
            ...turn('mushrooms'),
            factualSummary: 'Paul cooks to gain weight. He wants to start small.',
            supportingEvidence:
              "Step 1 Q5: 'I still love any kind of game and competition.' Q19: wants transferable life skills.",
            unknowns: 'No customer interviews. Pricing is unknown.',
          },
        ],
      });
    const root = fixture.nativeElement as HTMLElement;
    const field = root.querySelector('textarea') as HTMLTextAreaElement;
    field.value = 'mushrooms';
    field.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    (root.querySelector('[aria-label="Send"]') as HTMLButtonElement).click();
    fixture.detectChanges();

    const lists = [...root.querySelectorAll('.reading ul')];
    expect(lists).toHaveLength(3);
    expect([...lists[0].querySelectorAll('li')].map((item) => item.textContent?.trim())).toEqual([
      'Paul cooks to gain weight.',
      'He wants to start small.',
    ]);
    expect([...lists[1].querySelectorAll('li')].map((item) => item.textContent?.trim())).toEqual([
      "Step 1 Q5: 'I still love any kind of game and competition.'",
      'Q19: wants transferable life skills.',
    ]);
    expect([...lists[2].querySelectorAll('li')].map((item) => item.textContent?.trim())).toEqual([
      'No customer interviews.',
      'Pricing is unknown.',
    ]);
  });

  it('lists the questionnaires read for a chat as sources', () => {
    const root = fixture.nativeElement as HTMLElement;
    expect(root.querySelector('.sources')).toBeNull();

    const field = root.querySelector('textarea') as HTMLTextAreaElement;
    field.value = 'Test';
    field.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    (root.querySelector('[aria-label="Send"]') as HTMLButtonElement).click();
    fixture.detectChanges();

    const sources = () => root.querySelector('.sources') as HTMLElement;
    const labels = () =>
      [...sources().querySelectorAll('.source-item')].map((button) =>
        [...button.querySelectorAll('.source-name, .source-file')]
          .map((node) => node.textContent?.trim())
          .join(' '),
      );
    expect(sources().querySelector('#sources-heading')?.textContent?.trim()).toBe('Sources');
    expect(labels()).toEqual([
      'Paul Paul_Questionnaire.md',
      'Nick Nick_Questionnaire.md',
      'Zach Zach_Questionnaire.md',
      'Evaluation criteria EVALUATION_CRITERIA.md',
      'Alignment finder Paul_Step_2_Alignment_Finder.md',
      'Research pipeline RESEARCH_PIPELINE.md',
    ]);
    expect(sources().querySelector('.source-item')?.getAttribute('aria-label')).toBe(
      'Paul questionnaire, Paul_Questionnaire.md',
    );

    if (typeof HTMLDialogElement.prototype.showModal !== 'function') {
      HTMLDialogElement.prototype.showModal = function showModal(this: HTMLDialogElement) {
        this.setAttribute('open', '');
      };
    }

    (sources().querySelector('.source-item') as HTMLButtonElement).click();
    fixture.detectChanges();

    expect(root.querySelector('#questionnaire-title')?.textContent?.trim()).toBe('Paul');

    (root.querySelector('.new-chat') as HTMLButtonElement).click();
    fixture.detectChanges();
    expect(root.querySelector('.sources')).toBeNull();
  });

  it('shows a spinner and cycles status while the idea is researched', () => {
    const pending = new Subject<GradedReading>();
    research = (prompt: string) => {
      prompts.push(prompt);
      return pending;
    };

    const root = fixture.nativeElement as HTMLElement;
    const field = root.querySelector('textarea') as HTMLTextAreaElement;
    field.value = 'Test';
    field.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    const send = () => root.querySelector('.send') as HTMLButtonElement;
    send().click();
    fixture.detectChanges();

    const note = () => root.querySelector('.activity') as HTMLElement;
    expect(send().getAttribute('aria-label')).toBe('Generating');
    expect(send().getAttribute('aria-busy')).toBe('true');
    expect(send().querySelector('.spinner')).not.toBeNull();
    expect(root.querySelector('.activity-row .spin')).not.toBeNull();
    expect(note().textContent?.trim()).toBe('Reading the idea...');

    note().dispatchEvent(new Event('animationiteration'));
    fixture.detectChanges();
    expect(note().textContent?.trim()).toBe('Reading the questionnaires...');

    note().dispatchEvent(new Event('animationiteration'));
    fixture.detectChanges();
    expect(note().textContent?.trim()).toBe('Asking the model...');

    note().dispatchEvent(new Event('animationiteration'));
    fixture.detectChanges();
    expect(note().textContent?.trim()).toBe('Checking the reading...');

    note().dispatchEvent(new Event('animationiteration'));
    fixture.detectChanges();
    expect(note().textContent?.trim()).toBe('Reading the idea...');

    pending.next(reading);
    fixture.detectChanges();

    expect(root.querySelector('[aria-label="Send"]')).not.toBeNull();
    expect(root.querySelector('.spinner')).toBeNull();
    expect(root.querySelector('.activity-row')).toBeNull();
    expect(root.textContent).toContain('A test idea.');
  });

  it('hides the example once the search has text', () => {
    const field = fixture.nativeElement.querySelector('textarea') as HTMLTextAreaElement;
    field.value = 'mushrooms';
    field.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('.rotating')).toBeNull();

    field.value = '';
    field.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('.rotating')?.textContent?.trim()).toBe('ZMS');
  });

  it('caps the search at 1000 characters', () => {
    const field = fixture.nativeElement.querySelector('textarea') as HTMLTextAreaElement;
    expect(field.getAttribute('maxlength')).toBe('1000');
    expect(fixture.nativeElement.textContent).toContain('0 / 1000');

    field.value = 'a'.repeat(1001);
    field.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    expect(field.value.length).toBe(1000);
    expect(fixture.nativeElement.textContent).toContain('1000 / 1000');
  });

  it('lists questionnaires in the sidebar and filters them', () => {
    const root = fixture.nativeElement as HTMLElement;
    expect(root.querySelector('.new-chat')?.textContent).toContain('New chat');
    expect(root.textContent).toContain('Questionnaires');
    const questionnaires = root.querySelector('#questionnaires-heading');
    const newChat = root.querySelector('.new-chat');
    expect(
      newChat &&
        questionnaires &&
        newChat.compareDocumentPosition(questionnaires) & Node.DOCUMENT_POSITION_FOLLOWING,
    ).toBeTruthy();
    expect(root.querySelector('.sidebar-list .file')).not.toBeNull();
    expect(root.textContent).toContain('Paul');
    expect(root.textContent).toContain('Recents');
    expect(root.textContent).toContain('No chats yet.');

    const search = root.querySelector('.sidebar-search input') as HTMLInputElement;
    search.value = 'paul';
    search.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    const names = [...root.querySelectorAll('.sidebar-list button')].map((button) =>
      button.textContent?.trim(),
    );
    expect(names).toEqual(['Paul']);
  });

  it('lists the docs from docs/ai in the sidebar and in sources', () => {
    const root = fixture.nativeElement as HTMLElement;
    const docs = root.querySelector('#docs-heading');
    const questionnaires = root.querySelector('#questionnaires-heading');
    const recents = root.querySelector('#recents-heading');
    expect(docs?.textContent?.trim()).toBe('Docs');
    expect(
      questionnaires &&
        docs &&
        questionnaires.compareDocumentPosition(docs) & Node.DOCUMENT_POSITION_FOLLOWING,
    ).toBeTruthy();
    expect(
      docs && recents && docs.compareDocumentPosition(recents) & Node.DOCUMENT_POSITION_FOLLOWING,
    ).toBeTruthy();

    const docNames = () =>
      [...(docs?.closest('section')?.querySelectorAll('button') ?? [])].map((button) =>
        button.textContent?.trim(),
      );
    expect(docNames()).toEqual(['Evaluation criteria', 'Alignment finder', 'Research pipeline']);

    const search = root.querySelector('.sidebar-search input') as HTMLInputElement;
    search.value = 'alignment';
    search.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    expect(docNames()).toEqual(['Alignment finder']);

    search.value = '';
    search.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    const field = root.querySelector('textarea') as HTMLTextAreaElement;
    field.value = 'Test';
    field.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    (root.querySelector('[aria-label="Send"]') as HTMLButtonElement).click();
    fixture.detectChanges();

    const sources = root.querySelector('.sources') as HTMLElement;
    expect(sources.querySelector('.source-item')?.getAttribute('aria-label')).toBe(
      'Paul questionnaire, Paul_Questionnaire.md',
    );
    const alignment = [...sources.querySelectorAll('.source-item')].find(
      (button) =>
        button.getAttribute('aria-label') ===
        'Alignment finder document, Paul_Step_2_Alignment_Finder.md',
    ) as HTMLButtonElement;
    expect(alignment).toBeTruthy();

    if (typeof HTMLDialogElement.prototype.showModal !== 'function') {
      HTMLDialogElement.prototype.showModal = function showModal(this: HTMLDialogElement) {
        this.setAttribute('open', '');
      };
    }

    alignment.click();
    fixture.detectChanges();
    expect(root.querySelector('#questionnaire-title')?.textContent?.trim()).toBe(
      'Alignment finder',
    );
  });

  it('lists recent chats, filters them, and opens one', () => {
    chatPage = {
      items: [
        { id: 'chat-mushrooms', prompt: 'mushrooms', createdAt: '2026-11-23T18:00:00Z' },
        { id: 'chat-fixtures', prompt: 'shop fixtures', createdAt: '2026-11-23T17:00:00Z' },
      ],
    };
    openIdea = (id: string) => {
      const prompt = id === 'chat-mushrooms' ? 'mushrooms' : 'shop fixtures';
      const factualSummary =
        id === 'chat-mushrooms' ? 'Mushrooms grow in the dark.' : 'Fixtures hold merchandise.';
      return of(chat(prompt, factualSummary, id));
    };

    const page = TestBed.createComponent(DashboardPage);
    page.detectChanges();
    const root = page.nativeElement as HTMLElement;
    const recents = () => root.querySelector('[aria-labelledby="recents-heading"]') as HTMLElement;
    const labels = () =>
      [...recents().querySelectorAll('button:not(.delete-chat)')].map((button) =>
        button.textContent?.trim(),
      );

    expect(labels()).toEqual(['mushrooms', 'shop fixtures']);
    expect(root.textContent).not.toContain('No chats yet.');

    const search = root.querySelector('.sidebar-search input') as HTMLInputElement;
    search.value = 'shop';
    search.dispatchEvent(new Event('input'));
    page.detectChanges();
    expect(labels()).toEqual(['shop fixtures']);

    search.value = 'zzzz';
    search.dispatchEvent(new Event('input'));
    page.detectChanges();
    expect(recents().textContent).toContain('No matches.');

    search.value = '';
    search.dispatchEvent(new Event('input'));
    page.detectChanges();

    (recents().querySelector('button:not(.delete-chat)') as HTMLButtonElement).click();
    page.detectChanges();

    expect(recents().querySelector('button')?.getAttribute('aria-pressed')).toBe('true');
    expect(root.textContent).toContain('Mushrooms grow in the dark.');
    expect(root.querySelector('.user-turn')?.textContent?.trim()).toBe('mushrooms');
    expect(root.querySelector('.thread .layer')).toBeNull();
    expect((root.querySelector('textarea') as HTMLTextAreaElement).value).toBe('');

    (root.querySelector('.new-chat') as HTMLButtonElement).click();
    page.detectChanges();

    expect(recents().querySelector('[aria-pressed="true"]')).toBeNull();
    expect(root.querySelector('.thread')).toBeNull();
    expect((root.querySelector('textarea') as HTMLTextAreaElement).value).toBe('');
  });

  it('keeps the thread layout while another chat loads', async () => {
    const pending = new Subject<GradedReading>();
    chatPage = {
      items: [
        { id: 'chat-mushrooms', prompt: 'mushrooms', createdAt: '2026-11-23T18:00:00Z' },
        { id: 'chat-fixtures', prompt: 'shop fixtures', createdAt: '2026-11-23T17:00:00Z' },
      ],
    };
    openIdea = (id: string) => {
      if (id === 'chat-fixtures') {
        return pending;
      }
      return of(chat('mushrooms', 'Mushrooms grow in the dark.', id));
    };

    const page = TestBed.createComponent(DashboardPage);
    page.detectChanges();
    const root = page.nativeElement as HTMLElement;
    const recents = () => root.querySelector('[aria-labelledby="recents-heading"]') as HTMLElement;
    const open = (label: string) =>
      (
        [...recents().querySelectorAll('button:not(.delete-chat)')].find(
          (button) => button.textContent?.trim() === label,
        ) as HTMLButtonElement
      ).click();

    open('mushrooms');
    page.detectChanges();
    expect(root.querySelector('.home')?.classList.contains('has-thread')).toBe(true);
    expect(root.textContent).toContain('Mushrooms grow in the dark.');
    expect(root.querySelector('.sources')).not.toBeNull();

    open('shop fixtures');
    page.detectChanges();

    expect(root.querySelector('.home')?.classList.contains('has-thread')).toBe(true);
    expect(root.querySelector('h1')).toBeNull();
    expect(root.querySelector('.thread')).not.toBeNull();
    expect(root.querySelector('.thread')?.getAttribute('aria-busy')).toBe('true');
    expect(root.querySelector('.thread .spin')).not.toBeNull();
    expect(root.querySelector('.chat-loading')?.textContent).toContain('Loading the chat.');
    expect(root.querySelector('.user-turn')).toBeNull();
    expect(root.textContent).not.toContain('Mushrooms grow in the dark.');
    expect(root.querySelector('.sources')).not.toBeNull();
    expect(root.textContent).not.toContain('What should we build from the questionnaires?');

    pending.next(chat('shop fixtures', 'Fixtures hold merchandise.', 'chat-fixtures'));
    page.detectChanges();

    expect(root.querySelector('.thread')?.getAttribute('aria-busy')).toBe('true');
    expect(root.querySelector('.chat-loading')?.textContent).toContain('Loading the chat.');
    expect(root.textContent).not.toContain('Fixtures hold merchandise.');

    await new Promise((resolve) => setTimeout(resolve, 200));
    page.detectChanges();

    expect(root.querySelector('.thread')?.getAttribute('aria-busy')).toBeNull();
    expect(root.querySelector('.chat-loading')).toBeNull();
    expect(root.querySelector('.user-turn')?.textContent?.trim()).toBe('shop fixtures');
    expect(root.textContent).toContain('Fixtures hold merchandise.');
  });

  it('adds a sent idea to recents', () => {
    research = (prompt: string) => {
      prompts.push(prompt);
      chatPage = {
        items: [{ id: 'chat-1', prompt, createdAt: '2026-11-23T18:00:00Z' }],
      };
      return of(chat(prompt, 'A test idea.', 'chat-1'));
    };

    const root = fixture.nativeElement as HTMLElement;
    const field = root.querySelector('textarea') as HTMLTextAreaElement;
    field.value = 'mushrooms';
    field.dispatchEvent(new Event('input'));
    fixture.detectChanges();
    (root.querySelector('[aria-label="Send"]') as HTMLButtonElement).click();
    fixture.detectChanges();

    const recents = root.querySelector('[aria-labelledby="recents-heading"]') as HTMLElement;
    const button = recents.querySelector('button') as HTMLButtonElement;
    expect(button.textContent?.trim()).toBe('mushrooms');
    expect(button.getAttribute('aria-pressed')).toBe('true');
  });

  it('keeps a follow-up in the open chat', () => {
    const pending = new Subject<GradedReading>();
    research = (prompt: string) => {
      prompts.push(prompt);
      chatPage = { items: [{ id: 'chat-1', prompt, createdAt: '2026-11-23T18:00:00Z' }] };
      return of(chat(prompt, 'First reading.', 'chat-1'));
    };
    continueChat = (id: string, prompt: string) => {
      continued.push(`${id}:${prompt}`);
      return pending;
    };

    const root = fixture.nativeElement as HTMLElement;
    const field = () => root.querySelector('textarea') as HTMLTextAreaElement;
    const send = () => root.querySelector('.send') as HTMLButtonElement;
    const userTurns = () =>
      [...root.querySelectorAll('.user-turn')].map((node) => node.textContent?.trim());

    field().value = 'hey test';
    field().dispatchEvent(new Event('input'));
    fixture.detectChanges();
    send().click();
    fixture.detectChanges();

    field().value = 'testing again';
    field().dispatchEvent(new Event('input'));
    fixture.detectChanges();
    send().click();
    fixture.detectChanges();

    expect(userTurns()).toEqual(['hey test', 'testing again']);
    expect(root.textContent).toContain('First reading.');
    expect(root.textContent).not.toContain('Second reading.');

    pending.next({
      id: 'chat-1',
      prompt: 'hey test',
      createdAt: '2026-11-23T18:00:00Z',
      turns: [
        turn('hey test', 'First reading.'),
        {
          prompt: 'testing again',
          createdAt: '2026-11-23T18:01:00Z',
          factualSummary: 'Second reading.',
          supportingEvidence: 'The founder wrote testing again.',
          aiInterpretation: 'Still not evidence of demand.',
          unknowns: 'No interviews.',
        },
      ],
    });
    fixture.detectChanges();

    expect(userTurns()).toEqual(['hey test', 'testing again']);
    expect(root.textContent).toContain('First reading.');
    expect(root.textContent).toContain('Second reading.');
    expect(continued).toEqual(['chat-1:testing again']);
    const recents = root.querySelector('[aria-labelledby="recents-heading"]') as HTMLElement;
    expect(recents.querySelectorAll('.recent').length).toBe(1);
    expect(recents.textContent).toContain('hey test');

    (root.querySelector('.new-chat') as HTMLButtonElement).click();
    fixture.detectChanges();
    field().value = 'fresh';
    field().dispatchEvent(new Event('input'));
    fixture.detectChanges();
    (root.querySelector('[aria-label="Send"]') as HTMLButtonElement).click();
    fixture.detectChanges();

    expect(prompts).toEqual(['hey test', 'fresh']);
    expect(continued).toEqual(['chat-1:testing again']);
  });

  it('keeps an in-flight question on the chat that sent it', async () => {
    const first = new Subject<GradedReading>();
    const second = new Subject<GradedReading>();
    chatPage = {
      items: [{ id: 'chat-fixtures', prompt: 'shop fixtures', createdAt: '2026-11-23T17:00:00Z' }],
    };
    openIdea = (id: string) => {
      if (id === 'chat-testing') {
        return of(chat('Testing', 'A fresh idea.', 'chat-testing'));
      }
      return of(chat('shop fixtures', 'Fixtures hold merchandise.', 'chat-fixtures'));
    };
    research = (prompt: string) => {
      prompts.push(prompt);
      return first;
    };
    continueChat = (id: string, prompt: string) => {
      continued.push(`${id}:${prompt}`);
      return second;
    };

    const page = TestBed.createComponent(DashboardPage);
    page.detectChanges();
    const root = page.nativeElement as HTMLElement;
    const field = () => root.querySelector('textarea') as HTMLTextAreaElement;
    const send = () => root.querySelector('.send') as HTMLButtonElement;
    const recents = () => root.querySelector('[aria-labelledby="recents-heading"]') as HTMLElement;
    const userTurns = () =>
      [...root.querySelectorAll('.user-turn')].map((node) => node.textContent?.trim());

    field().value = 'Testing';
    field().dispatchEvent(new Event('input'));
    page.detectChanges();
    send().click();
    page.detectChanges();

    expect(userTurns()).toEqual(['Testing']);
    expect(root.querySelector('.activity')).not.toBeNull();

    (recents().querySelector('button:not(.delete-chat)') as HTMLButtonElement).click();
    page.detectChanges();

    expect(userTurns()).toEqual(['shop fixtures']);
    expect(root.textContent).toContain('Fixtures hold merchandise.');
    expect(root.querySelector('.activity')).toBeNull();
    expect(recents().querySelector('button:not(.delete-chat)')?.getAttribute('aria-pressed')).toBe(
      'true',
    );

    field().value = 'another';
    field().dispatchEvent(new Event('input'));
    page.detectChanges();

    expect(send().disabled).toBe(false);
    expect(send().getAttribute('aria-label')).toBe('Send');
    send().click();
    page.detectChanges();

    expect(prompts).toEqual(['Testing']);
    expect(continued).toEqual(['chat-fixtures:another']);
    expect(userTurns()).toEqual(['shop fixtures', 'another']);
    expect(root.querySelector('.activity')).not.toBeNull();
    expect(root.textContent).not.toContain('A fresh idea.');

    chatPage = {
      items: [
        { id: 'chat-testing', prompt: 'Testing', createdAt: '2026-11-23T18:00:00Z' },
        { id: 'chat-fixtures', prompt: 'shop fixtures', createdAt: '2026-11-23T17:00:00Z' },
      ],
    };
    first.next(chat('Testing', 'A fresh idea.', 'chat-testing'));
    page.detectChanges();

    expect(userTurns()).toEqual(['shop fixtures', 'another']);
    expect(root.textContent).toContain('Fixtures hold merchandise.');
    expect(root.textContent).not.toContain('A fresh idea.');
    expect(recents().querySelector('[aria-pressed="true"]')?.textContent?.trim()).toBe(
      'shop fixtures',
    );
    expect(
      [...recents().querySelectorAll('button:not(.delete-chat)')].map((button) =>
        button.textContent?.trim(),
      ),
    ).toEqual(['Testing', 'shop fixtures']);

    (recents().querySelector('button:not(.delete-chat)') as HTMLButtonElement).click();
    page.detectChanges();
    expect(root.querySelector('.chat-loading')?.textContent).toContain('Loading the chat.');

    await new Promise((resolve) => setTimeout(resolve, 200));
    page.detectChanges();

    expect(userTurns()).toEqual(['Testing']);
    expect(root.textContent).toContain('A fresh idea.');
    expect(root.querySelector('.activity')).toBeNull();
  });

  it('deletes a recent chat and closes it when that chat is open', async () => {
    chatPage = {
      items: [
        { id: 'chat-mushrooms', prompt: 'mushrooms', createdAt: '2026-11-23T18:00:00Z' },
        { id: 'chat-fixtures', prompt: 'shop fixtures', createdAt: '2026-11-23T17:00:00Z' },
      ],
    };
    openIdea = () => of(chat('mushrooms', 'A test idea.', 'chat-mushrooms'));

    const page = TestBed.createComponent(DashboardPage);
    page.detectChanges();
    const root = page.nativeElement as HTMLElement;
    const recents = () => root.querySelector('[aria-labelledby="recents-heading"]') as HTMLElement;
    const labels = () =>
      [...recents().querySelectorAll('button:not(.delete-chat)')].map((button) =>
        button.textContent?.trim(),
      );

    (recents().querySelector('button:not(.delete-chat)') as HTMLButtonElement).click();
    page.detectChanges();
    expect(root.querySelector('.user-turn')?.textContent?.trim()).toBe('mushrooms');

    (recents().querySelector('[aria-label="Delete mushrooms"]') as HTMLButtonElement).click();
    page.detectChanges();

    expect(removed).toEqual([]);
    expect(recents().querySelector('.confirm')?.textContent).toContain('Are you sure?');
    expect(root.querySelector('.thread .confirm')).toBeNull();
    expect(labels()).toEqual(['Cancel', 'Delete', 'shop fixtures']);
    expect(root.querySelector('.user-turn')?.textContent?.trim()).toBe('mushrooms');

    (root.querySelector('.confirm-yes') as HTMLButtonElement).click();
    page.detectChanges();

    expect(root.querySelector('.is-deleting')?.textContent).toContain('Deleting the chat.');
    expect(root.querySelector('.thread .chat-loading')?.textContent).toContain('Deleting the chat.');
    expect(root.querySelector('.thread')?.getAttribute('aria-busy')).toBe('true');
    expect(root.querySelector('.user-turn')).toBeNull();
    expect(recents().querySelectorAll('.recent').length).toBe(2);

    await new Promise((resolve) => setTimeout(resolve, 200));
    page.detectChanges();

    expect(removed).toEqual(['chat-mushrooms']);
    expect(labels()).toEqual(['shop fixtures']);
    expect(root.querySelector('.user-turn')).toBeNull();
    expect(root.querySelector('.thread')).toBeNull();
    expect(root.querySelector('.confirm')).toBeNull();
    expect(recents().querySelector('[aria-label="Delete shop fixtures"]')).not.toBeNull();
  });

  it('leaves the chat when delete is cancelled', () => {
    chatPage = {
      items: [{ id: 'chat-mushrooms', prompt: 'mushrooms', createdAt: '2026-11-23T18:00:00Z' }],
    };
    openIdea = () => of(chat('mushrooms', 'A test idea.', 'chat-mushrooms'));

    const page = TestBed.createComponent(DashboardPage);
    page.detectChanges();
    const root = page.nativeElement as HTMLElement;
    const recents = root.querySelector('[aria-labelledby="recents-heading"]') as HTMLElement;

    (recents.querySelector('button:not(.delete-chat)') as HTMLButtonElement).click();
    page.detectChanges();
    (recents.querySelector('[aria-label="Delete mushrooms"]') as HTMLButtonElement).click();
    page.detectChanges();
    const cancel = [...recents.querySelectorAll('.confirm button')].find(
      (button) => button.textContent?.trim() === 'Cancel',
    );
    (cancel as HTMLButtonElement).click();
    page.detectChanges();

    expect(removed).toEqual([]);
    expect(root.querySelector('.confirm')).toBeNull();
    expect(recents.textContent).toContain('mushrooms');
    expect(root.querySelector('.user-turn')?.textContent?.trim()).toBe('mushrooms');
  });

  it('keeps the chat when delete fails', async () => {
    chatPage = {
      items: [{ id: 'chat-mushrooms', prompt: 'mushrooms', createdAt: '2026-11-23T18:00:00Z' }],
    };
    removeIdea = () => throwError(() => new Error('offline'));

    const page = TestBed.createComponent(DashboardPage);
    page.detectChanges();
    const root = page.nativeElement as HTMLElement;
    const recents = root.querySelector('[aria-labelledby="recents-heading"]') as HTMLElement;

    (recents.querySelector('[aria-label="Delete mushrooms"]') as HTMLButtonElement).click();
    page.detectChanges();
    (root.querySelector('.confirm-yes') as HTMLButtonElement).click();
    page.detectChanges();
    expect(recents.querySelector('.is-deleting')?.textContent).toContain('Deleting the chat.');

    await new Promise((resolve) => setTimeout(resolve, 200));
    page.detectChanges();

    expect(recents.querySelectorAll('.recent').length).toBe(1);
    expect(recents.textContent).toContain('The chat could not be deleted.');
    expect(recents.querySelector('.confirm')?.textContent).toContain('Are you sure?');
  });

  it('says when chats cannot be loaded', () => {
    listIdeas = () => throwError(() => new Error('offline'));
    const page = TestBed.createComponent(DashboardPage);
    page.detectChanges();

    expect(page.nativeElement.textContent).toContain('Chats could not be loaded.');
    expect(page.nativeElement.querySelector('textarea')).not.toBeNull();
  });

  it('starts a new chat from the sidebar', () => {
    const root = fixture.nativeElement as HTMLElement;
    const field = root.querySelector('textarea') as HTMLTextAreaElement;
    field.value = 'mushrooms';
    field.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    (root.querySelector('.new-chat') as HTMLButtonElement).click();
    fixture.detectChanges();

    expect(field.value).toBe('');
    expect(root.querySelector('.rotating')).not.toBeNull();
    expect(document.activeElement).toBe(field);
  });

  it('drags the sidebar wider and remembers the width', () => {
    const root = fixture.nativeElement as HTMLElement;
    const slot = root.querySelector('.sidebar-slot') as HTMLElement;
    const handle = root.querySelector('[aria-label="Resize sidebar"]') as HTMLElement;

    expect(slot.style.getPropertyValue('--sidebar-width')).toBe('264px');
    expect(handle.getAttribute('aria-valuenow')).toBe('264');

    handle.dispatchEvent(
      new PointerEvent('pointerdown', { clientX: 300, button: 0, bubbles: true }),
    );
    document.dispatchEvent(new PointerEvent('pointermove', { clientX: 380 }));
    document.dispatchEvent(new PointerEvent('pointerup', { clientX: 380 }));
    fixture.detectChanges();

    expect(slot.style.getPropertyValue('--sidebar-width')).toBe('344px');
    expect(handle.getAttribute('aria-valuenow')).toBe('344');
    expect(localStorage.getItem('founders-sidebar-width')).toBe('344');
    expect(slot.classList.contains('is-resizing')).toBe(false);

    handle.dispatchEvent(new KeyboardEvent('keydown', { key: 'ArrowLeft', bubbles: true }));
    fixture.detectChanges();

    expect(slot.style.getPropertyValue('--sidebar-width')).toBe('328px');

    handle.dispatchEvent(
      new PointerEvent('pointerdown', { clientX: 300, button: 0, bubbles: true, detail: 2 }),
    );
    fixture.detectChanges();

    expect(slot.style.getPropertyValue('--sidebar-width')).toBe('264px');
    expect(localStorage.getItem('founders-sidebar-width')).toBe('264');
  });

  it('restores a saved sidebar width', () => {
    localStorage.setItem('founders-sidebar-width', '320');
    const again = TestBed.createComponent(DashboardPage);
    again.detectChanges();
    const slot = again.nativeElement.querySelector('.sidebar-slot') as HTMLElement;

    expect(slot.style.getPropertyValue('--sidebar-width')).toBe('320px');
    again.destroy();
  });

  it('closes and reopens the sidebar', () => {
    const root = fixture.nativeElement as HTMLElement;
    const slot = () => root.querySelector('.sidebar-slot') as HTMLElement;

    (root.querySelector('[aria-label="Close sidebar"]') as HTMLButtonElement).click();
    fixture.detectChanges();

    expect(slot().classList.contains('is-closed')).toBe(true);
    expect(root.querySelector('aside')?.getAttribute('aria-hidden')).toBe('true');
    expect(root.querySelector('[aria-label="Open sidebar"]')?.hasAttribute('aria-hidden')).toBe(
      false,
    );

    (root.querySelector('[aria-label="Open sidebar"]') as HTMLButtonElement).click();
    fixture.detectChanges();

    expect(slot().classList.contains('is-closed')).toBe(false);
    expect(root.querySelector('aside')?.hasAttribute('aria-hidden')).toBe(false);
    expect(root.querySelector('[aria-label="Open sidebar"]')?.getAttribute('aria-hidden')).toBe(
      'true',
    );
  });

  it('switches color mode from the bottom of the sidebar', () => {
    const root = fixture.nativeElement as HTMLElement;
    const aside = root.querySelector('aside') as HTMLElement;
    const foot = root.querySelector('.sidebar-foot') as HTMLElement;
    const button = foot.querySelector('button') as HTMLButtonElement;

    expect(aside.lastElementChild).toBe(foot);
    expect(button.textContent).toContain('Dark mode');
    expect(button.getAttribute('aria-label')).toBe('Switch to dark mode');
    expect(document.documentElement.dataset['theme']).toBe('light');

    button.click();
    fixture.detectChanges();

    expect(document.documentElement.dataset['theme']).toBe('dark');
    expect(localStorage.getItem('founders-theme')).toBe('dark');
    expect(button.textContent).toContain('Light mode');
    expect(button.getAttribute('aria-pressed')).toBe('true');
    expect(button.getAttribute('aria-label')).toBe('Switch to light mode');

    button.click();
    fixture.detectChanges();

    expect(document.documentElement.dataset['theme']).toBe('light');
    expect(button.textContent).toContain('Dark mode');
    expect(button.getAttribute('aria-pressed')).toBe('false');
  });

  it('keeps the sidebar in a drawer on a narrow window and docks it again when the window grows', () => {
    const listeners: Array<(event: MediaQueryListEvent) => void> = [];
    const query = {
      matches: true,
      addEventListener: (_type: string, listener: (event: MediaQueryListEvent) => void) => {
        listeners.push(listener);
      },
      removeEventListener: () => undefined,
    };
    const original = window.matchMedia?.bind(window);
    window.matchMedia = (queryText: string) => {
      if (queryText === '(max-width: 48rem)') {
        return query as unknown as MediaQueryList;
      }
      if (original) {
        return original(queryText);
      }
      return {
        matches: false,
        addEventListener() {},
        removeEventListener() {},
      } as unknown as MediaQueryList;
    };

    const phone = TestBed.createComponent(DashboardPage);
    phone.detectChanges();
    const slot = () => phone.nativeElement.querySelector('.sidebar-slot') as HTMLElement;
    expect(slot().classList.contains('is-closed')).toBe(true);

    query.matches = false;
    for (const listener of listeners) {
      listener({ matches: false } as MediaQueryListEvent);
    }
    phone.detectChanges();
    expect(slot().classList.contains('is-closed')).toBe(false);

    query.matches = true;
    for (const listener of listeners) {
      listener({ matches: true } as MediaQueryListEvent);
    }
    phone.detectChanges();
    expect(slot().classList.contains('is-closed')).toBe(true);

    phone.destroy();
    if (original) {
      window.matchMedia = original;
    } else {
      delete (window as { matchMedia?: typeof window.matchMedia }).matchMedia;
    }
  });
});
