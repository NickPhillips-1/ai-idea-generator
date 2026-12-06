# Evidence Bar and Evaluation Criteria

**Status:** Proposed first draft

## 1. Purpose and scope

The purpose of this rubric is to establish a consistent process for researching and evaluating physical-product business opportunities. The agent should identify genuine customer problems, investigate existing solutions, assess manufacturing feasibility, and gather evidence of commercial potential.

The objective is not to maximize the number of ideas generated, but to identify opportunities that warrant further investment of time and resources. The agent provides research and analysis; founders retain decision-making authority.

## 2. Evidence standards

Every research finding must distinguish between:

- **Fact (`factual_summary`, `supporting_evidence`):** Information directly supported by an identified source, including its `original_reference` and `retrieved_at`.
- **Interpretation (`ai_interpretation`):** A conclusion, estimate, or hypothesis derived from available information.
- **Unknown (`unknowns`):** Information that available evidence cannot establish.

Evidence must be relevant to the specific claim, sufficiently current for its purpose, and traceable to its original source. The agent should seek independent corroboration when practical and report conflicting evidence, sample limitations, and potential bias. Repeated copies of the same underlying source do not constitute independent evidence.

### Evidence hierarchy

| Evidence type | Examples | Appropriate use |
|---|---|---|
| Direct commercial evidence | Purchases, paid pilots, orders, actual supplier quotations | Establish observed commercial behavior or quoted costs within their scope |
| Direct customer evidence | Interviews, documented workflows, customer complaints | Establish reported problems and preferences |
| Indirect evidence | Product reviews, industry surveys, competitor listings | Identify patterns and support further investigation |
| Contextual evidence | Census counts, industry classifications, geography | Describe market structure, not demand |
| Speculation | Unsourced estimates, AI-generated assumptions | Generate hypotheses only |

Evidence strength depends on the claim being evaluated. For example, a supplier quotation may be strong evidence of quoted manufacturing cost but says nothing about customer demand.

Only a founder may change `verification_status` from `UNREVIEWED` to `CONFIRMED` or `REJECTED` after checking the citation. Confirmation establishes that the factual summary matches the source; it does not establish that the source is representative or that the AI interpretation is correct. New or refreshed findings and rewritten interpretations remain or return to `UNREVIEWED`. Confidence scores do not substitute for verification.

`ResearchFinding` is inserted with `verification_status` `UNREVIEWED`. No route updates that column.

### Current research limitations

US Census County Business Patterns is the only authorized research source for the current milestone. Interviews, product reviews, supplier quotations, competitor teardowns, and other sources described below are proposed future inputs and must not be collected automatically until authorized. Do not scrape the web to fill current evidence gaps.

Every Census finding must include the following in `unknowns`:

> US Census County Business Patterns (https://api.census.gov/data/, adapter CensusCountyBusinessPatternsAdapter) reports establishment structure for a geography and NAICS code. It can support statements like how many establishments were published for that category. It cannot support willingness to pay, a specific customer problem, manufacturing feasibility, unit cost, differentiation, or that a buyer wants a new product. Those remain unknowns until another authorized source exists.

The quote above is the required text. The worker stores a shorter sentence. When `unknowns` does not already contain `ResearchSourceAdapter.CENSUS_LIMIT`, `ResearchWorker` appends that constant. The constant says County Business Patterns reports establishment structure and cannot support willingness to pay, a customer problem, manufacturing feasibility, unit cost, differentiation, or buyer demand. It omits the URL, the adapter name, the sentence about establishment counts, and the line that those gaps remain until another authorized source exists.

Founder-fit grades, For us, Market, and the product-market fit grade are in sections 13–17. They do not change this evidence bar, `verification_status`, or who may record `ADVANCE`.

## 3. Customer problem

**Objective:** Establish whether an identifiable customer segment experiences a problem worth solving.

Someone wanting this outranks a market-size story. The useful evidence is a specific person who already has the problem, already uses a bad workaround, or would miss a version that exists. A clever build with nobody like that is the class-project failure. Time already spent on the idea is not that evidence. [The 18 Mistakes That Kill Startups](https://www.paulgraham.com/startupmistakes.html) puts the whole list through this one test. [How to Get Startup Ideas](https://www.paulgraham.com/startupideas.html) says the verb is notice, not invent.

The agent should investigate:

- Who experiences the problem and under what circumstances.
- How frequently the problem occurs and how severe its consequences are.
- Time, money, effort, or convenience lost because of the problem.
- Existing products, manual workarounds, and spending used to address it.
- Whether customers are dissatisfied with current solutions.
- Who uses the product and who makes the purchasing decision.

**Acceptable evidence:** Authorized customer interviews, documented workflows, credible surveys, customer complaints, and records of existing workarounds or expenditures.

**Evidence bar:** Identify a specific customer segment, document an actual problem, and establish a meaningful consequence or incentive to solve it. Seek corroboration from independent customers or other relevant evidence; a single anecdote may identify a lead but does not establish widespread demand.

**Blocks ADVANCE:** The problem is inferred solely from establishment counts, general assumptions, or AI speculation; or its significance remains unsupported.

## 4. Market structure and demand

**Objective:** Determine who could purchase the product and whether there is evidence that they would do so.

This section is context. It does not outrank section 3. Establishment counts and a total addressable market describe structure. They are not a person who wants the product, and they do not raise a product-market fit grade. [Billionaires Build](https://www.paulgraham.com/ace.html) treats a huge market as a path that usually starts from a small group that already exists. [How to Convince Investors](https://www.paulgraham.com/convince.html) asks for evidence of success so far, which is users, not a sizing slide.

The agent should investigate:

- Target customer segment, geography, and relevant industry classifications.
- Number of potential customer establishments or individuals, with units clearly identified.
- Relevant purchasing behavior, existing expenditures, and demand indicators.
- The portion of the market that could realistically be served through available distribution channels.
- Relevant market trends, seasonality, and limitations in available data.

**Acceptable evidence:** Authorized Census data for establishment structure; future authorized industry reports, customer research, purchasing records, and sales data for demand-related claims.

**Evidence bar:** Establish a sourced market structure and separate evidence of customer demand. Market size estimates must state assumptions, geography, period, and units. Evidence of demand for an existing product category must not be represented as proven demand for the proposed product.

**Blocks ADVANCE:** Establishment counts are treated as demand; market estimates are unsupported; material demand assumptions remain untested; or unreviewed Census findings are treated as confirmed.

## 5. Competition

**Objective:** Understand how customers currently solve the problem and what alternatives the proposed product would face.

The useful question is the bad alternative a specific user already uses, including doing nothing. A competitor checklist does not outrank that.

The agent should investigate:

- Direct competitors selling comparable products.
- Indirect competitors, substitute products, manual workarounds, and the option of doing nothing.
- Product functionality, pricing, availability, and target customers.
- Recurring customer complaints and documented limitations of existing solutions.
- Relevant barriers to entry, distribution advantages, and established customer relationships.

**Acceptable evidence:** Future authorized competitor catalogs, product specifications, documented teardowns, pricing records, customer reviews, and interviews.

**Evidence bar:** Identify and document relevant existing alternatives and compare their capabilities and limitations against the customer problem. If no competitors are found, document the search scope and limitations rather than claiming that competition does not exist.

**Blocks ADVANCE:** Competition is unknown, alternatives are unsupported, or the opportunity depends on an unverified assumption that no adequate solution exists.

## 6. Differentiation

**Objective:** Establish a credible reason customers would choose the proposed product over existing alternatives.

The useful question is whether a specific user would pick this over the thing they already use. A feature checklist does not answer it.

The agent should investigate:

- Improvements in functionality, reliability, durability, usability, or convenience.
- Potential reductions in customer cost, time, or effort.
- Whether the proposed improvement addresses a documented customer need.
- Tradeoffs, switching costs, and ease of imitation.
- Whether customers value the proposed improvement enough to change their purchasing behavior.

**Acceptable evidence:** Future authorized customer interviews, comparative product testing, documented competitor limitations, prototype feedback, and purchasing behavior.

**Evidence bar:** Identify at least one specific, meaningful advantage over a relevant alternative and connect it to sourced customer needs or buyer comparisons. Untested product advantages must remain hypotheses until supported. A unique feature alone is not proof of customer value.

**Blocks ADVANCE:** Differentiation is only an AI interpretation, depends on unsupported performance claims, or lacks a sourced reason for customers to prefer the product.

## 7. Technical feasibility and manufacturing

**Objective:** Determine whether the proposed product can realistically be developed and manufactured within the founders' resources.

The founders have to be able to build this or learn to. An unknown manufacturing path stays unknown. For a physical product, check physics and the cost of the materials, and treat the production system as its own design. That tightens this section. It does not outrank section 3. In the Lex Fridman interview, Elon Musk treats physics as the constraint and the raw-material pile as the cost floor ([the interview](https://www.youtube.com/watch?v=DxREm3s1scA)). At the 2020 Air Warfare Symposium he describes the machine that builds the machine: the production system is a harder problem than one prototype ([the symposium](https://www.youtube.com/watch?v=sp8smJFaKYE)).

The agent should investigate:

- Required materials, components, manufacturing processes, and assembly methods.
- Technical complexity, equipment, expertise, and prototype requirements.
- Supplier availability, minimum order quantities, tooling, and production lead times.
- Relevant safety, regulatory, testing, and certification requirements.
- Quality control, maintenance, reliability, and production scalability.

**Acceptable evidence:** Future authorized manufacturer specifications, supplier quotations, engineering documentation, regulatory guidance, expert assessments, and prototype test results.

**Evidence bar:** Establish a credible, sourced manufacturing path with identified materials, processes, constraints, and major technical risks. Identify unresolved engineering questions and the resources required to resolve them. A finished prototype is not automatically required for preliminary advancement, but critical feasibility claims must have supporting evidence.

**Blocks ADVANCE:** No credible manufacturing path exists; critical technical or safety requirements remain unknown; or required resources demonstrably exceed agreed founder constraints without a viable alternative.

## 8. Pricing and cost

**Objective:** Establish whether the product could be sold at a price that customers will accept while covering its costs.

Once expenses and revenue have a trend, ask the default-alive question from [Default Alive or Default Dead?](https://www.paulgraham.com/aord.html): if expenses stay constant and that revenue trend continues, does the money on hand reach profitability? Early on, the answer is often unknown. Leave it unknown. Do not invent runway, margins, or capital limits the founders have not agreed. A missing spreadsheet does not outrank a user who wants the product. A finished spreadsheet does not replace one. [The 18 Mistakes That Kill Startups](https://www.paulgraham.com/startupmistakes.html) says making something users want is the hard part, and that ignoring price later is still a mistake.

The agent should investigate:

- Comparable product prices and evidence of customer willingness to pay.
- Materials, components, labor, assembly, packaging, and manufacturing costs.
- Tooling, prototyping, certification, and other startup costs.
- Shipping, fulfillment, sales fees, returns, warranty, and customer acquisition costs where applicable.
- Expected selling price, contribution margin, and break-even sales volume.

**Acceptable evidence:** Future authorized supplier quotations, manufacturer pricing, competitor listings, actual purchasing records, customer pricing research, and documented cost estimates.

**Evidence bar:** Attach sources to material price and cost claims. Distinguish quoted costs from estimates, and listed competitor prices from actual willingness to pay for the proposed product. State production quantity, currency, date, and assumptions where relevant. Calculate a preliminary cost model using conservative and optimistic scenarios when inputs permit.

Useful calculations:

- Contribution per unit = net selling price minus variable cost per unit.
- Contribution margin = contribution per unit divided by net selling price.
- Break-even units = fixed costs divided by contribution per unit, rounded up, when contribution is positive.

The `estimated_costs` field on `product_concept` remains a collection of notes until sources are attached. Calculated projections are not observed financial results.

**Blocks ADVANCE:** Material cost or price claims have no attached source; no credible path to positive contribution exists; or major cost categories remain unresolved to the extent that profitability cannot reasonably be assessed.

## 9. Commercial viability

**Objective:** Determine whether the combined evidence justifies further investment in the opportunity.

Commercial viability is not a separate numerical model score. The bands in sections 13–16 are not this judgment. They are not a weighted total, not a model confidence score, and not `verification_status`. A Strong band does not authorize `ADVANCE`. When a material category is missing, the product-market fit band stays Insufficient. It does not average the hole into a middling score. The agent should summarize the evidence across all preceding categories, identify material risks, present contrary evidence, and identify the next validation steps.

Before an opportunity advances, founders should be able to establish that:

- A genuine and meaningful customer problem exists.
- A reachable target market and credible demand indicators exist.
- Relevant alternatives have been investigated.
- A meaningful reason for customer preference is supported.
- A credible manufacturing path exists.
- Sourced pricing and cost information supports a plausible path to profitability.
- Remaining risks are identified and compatible with agreed founder constraints.

The founders must separately agree on capital limits, acceptable financial risk, target margins, available resources, and other business-specific thresholds. Until agreed, the agent must not invent these limits or claim they have been met.

## 10. Decision framework

Only founders record decisions. A grade does not append a `founder_decision` and does not make `ADVANCE` available. Decisions are append-only `founder_decision` records; subsequent decisions do not overwrite earlier ones.

| Decision | Meaning |
|---|---|
| `ADVANCE` | All mandatory evidence requirements are met and a founder judges further investment justified. |
| `INVESTIGATE` | Required evidence is missing or inconclusive; the opportunity remains open. |
| `REDESIGN` | A founder determines that the product concept should change to address identified limitations. |
| `ARCHIVE` | A founder determines that the opportunity should no longer be pursued. |

An opportunity cannot advance while any mandatory evidence requirement remains unmet. Missing evidence is not proof that an opportunity is bad. When Census is the only source, `INVESTIGATE` is the appropriate outcome for an opportunity that remains under consideration.

Phase 6 implements the founder decision endpoint (`POST /api/v1/opportunities/{id}/decisions`). Facts, interpretations, unknowns, and founder verification status must be displayed separately before ADVANCE is available, consistent with the existing project requirements.

`OpportunityService.decide` appends a `founder_decision` for the signed-in founder. It does not read findings, and a valid `ADVANCE` is stored. The `finding-review` template shows the factual summary, supporting evidence, AI interpretation, unknowns, and `verification_status` as separate blocks. The dashboard loads findings when session storage contains `founderslab.directionId`, and it renders that template when the list is not empty.

## 11. Required research output

For each opportunity, the agent should provide:

- Proposed product and target customer segment.
- Research findings organized by evaluation category.
- Source references and retrieval dates for factual claims.
- Clearly separated interpretations and unknowns.
- Supporting and contradictory evidence.
- Unmet evidence requirements and suggested next research steps.
- Preliminary financial calculations where sufficient inputs exist, with assumptions identified.
- For a generated idea, the grades in sections 15 through 17, with the questionnaire citations the founder-fit bands and For us used.

The agent must not fabricate citations, disguise assumptions as facts, treat absence of evidence as proof of absence, or make founder decisions.

## 12. Review and refinement

This rubric is an initial proposal. The founders should test it against several physical-product opportunities, including promising, weak, and insufficiently researched examples. Revise criteria that are ambiguous, impractical, or fail to distinguish supported opportunities from speculation. Any changes to authorized sources or founder-specific thresholds require team agreement.

## 13. Why this bar

A questionnaire grade asks whether that founder wants this specific thing, can build it or learn to, and is close enough to have noticed it. Time already spent, and a match on a market category, do not answer that. A product-market fit grade asks whether a specific user wants it enough to use a bad version now. Census establishment counts, a growth story, and a clever build do not answer it. When manufacturing or the cost path is unknown, the fit grade stays Insufficient instead of hiding the gap in an average. The cost question, once there is a trend, is whether the company is default alive. The grade does not invent runway. The next step when fit is missing is to recruit users by hand and release a minimal version. Doing that work does not raise the grade. Founders still decide whether to advance.

The essay set is the YC carousel [Essays by Paul Graham](https://www.ycombinator.com/library/carousel/Essays%20by%20Paul%20Graham). The operational tests were read at paulgraham.com. The carousel page itself is an index. These are the keep, add, and demote choices.

Kept, because the essay uses it to decide whether an idea is worth pursuing:

- Someone already wants it, including the founders when the problem is theirs. [How to Get Startup Ideas](https://www.paulgraham.com/startupideas.html), [The 18 Mistakes That Kill Startups](https://www.paulgraham.com/startupmistakes.html), [Billionaires Build](https://www.paulgraham.com/ace.html).
- Notice the problem from lived proximity. The same startup-ideas essay. A clever want with no proximity stays below Strong.
- Evidence of success so far, not a sizing story. [How to Convince Investors](https://www.paulgraham.com/convince.html). On this product that evidence is a recruited user, a workaround already in use, or a later disappointment result.
- Growth is what a startup is for, and it is not the same fact as current demand. [Startup = Growth](https://www.paulgraham.com/growth.html). The questionnaire fit basis says growth has not been seen. It is not a second score.
- Default alive or default dead, once expenses and revenue have a trend. [Default Alive or Default Dead?](https://www.paulgraham.com/aord.html). Unknown cost stays unknown.
- Founders can build it or learn to, checked as a gate. A firm boundary caps the grade. A skill list does not create it. Manufacturing still has to face physics and the production system. Musk's interviews above. They do not override users wanting this.
- Release a minimal version and recruit users manually as the next step. [The Hardest Lessons for Startups to Learn](https://www.paulgraham.com/startuplessons.html), [Do Things that Don't Scale](https://www.paulgraham.com/ds.html), [Relentlessly Resourceful](https://www.paulgraham.com/relres.html). The last essay's line is that making something people want is the destination and being relentlessly resourceful is how you get there. The basis can name that next step. It cannot fill missing evidence.

Added, because the previous rubric did not say it:

- Organic versus invented. [Why Smart People Have Bad Ideas](https://www.paulgraham.com/bronze.html) calls sunk time the still-life effect. Question 3, time and money already spent, is not a grade by itself.
- A class-project build cannot be Strong. [A Student's Guide to Startups](https://www.paulgraham.com/start.html) says customers have to want it and that an idea is only a beginning. Want without lived proximity stays Moderate.
- One product-market fit band capped by the weakest of whether people want this, whether it can be built, and whether the cost path is known.

Demoted or left out:

- Generic TAM checklists and competitor grids as a substitute for a user. Market structure stays in section 4 as context.
- Sunk-cost justification. [Why Smart People Have Bad Ideas](https://www.paulgraham.com/bronze.html).
- A numerical commercial score and the illustrative weights in [Paul_Step_2_Alignment_Finder.md](Paul_Step_2_Alignment_Finder.md). Those weights are not this grade.
- [The Equity Equation](https://www.paulgraham.com/equity.html). It decides whether a stock trade is worth it. It does not change an idea grade. No cap table here.
- [Why to Not Not Start a Startup](https://www.paulgraham.com/notnot.html). Reluctance to start is not an idea grade.
- [Before the Startup](https://www.paulgraham.com/before.html). Startups are counterintuitive and the useful advice is to learn by doing. That does not add a criterion. Initial confidence is not a grade.
- A monopoly or competition score. It would outrank "someone wants this."
- Sean Ellis's "very disappointed" question ([the survey writeup](https://blog.growthhackers.com/using-product-market-fit-to-drive-sustainable-growth-58e9124ee8db)) and Rahul Vohra's loop that segments those answers ([Superhuman](https://blog.superhuman.com/how-superhuman-built-an-engine-to-find-product-market-fit/)) are later evidence, after users exist. Andreessen's "a good market with a product that can satisfy that market" ([the 2007 essay](https://web.archive.org/web/20070701074943/blog.pmarca.com/2007/06/the-pmarca-gu-2.html)) is that later state. Ash Maurya's distinction is the same shape: problem/solution fit is demand you can show before the product is finished, and product-market fit is the market pulling the thing you built ([the note](https://ashmaurya.com/newsletter/2024-04-20)). This grade records the evidence we have. It does not claim either state from founder text.

## 14. Grade bands

Every grade uses the same four words. They are text. They are not a meter, a bar, or a probability.

| Band | Meaning |
| --- | --- |
| Strong | The test for that grade is met by a specific confirmed answer or by sourced user evidence. |
| Moderate | Part of the test is met. A material piece is still missing, so this is not Strong. |
| Weak | A real conflict, or a mild pull the founder already rated as casual. |
| Insufficient | Unknown. Missing answers, missing evidence, or a gap that has to stay visible. This is not zero. |

`IdeaGrader` assigns these words. The model does not. The HTTP fields are `band`, `basis`, and `citations` on `nick`, `paul`, `zach`, `productMarketFit`, `forUs`, and `market`, inside each item of a turn's `grades` array. The contract is [API_CONTRACTS.md](../api/API_CONTRACTS.md). The grades are computed when the idea response is built. They are not a database column and not a confidence score.

## 15. Questionnaire grades

One band per founder: Nick, Paul, and Zach. Each band is fit between that founder's confirmed answers and that idea. The graded text is a short name. A leading `Generated` label and its dash are dropped, and only the first eight words are graded. The rest of the generated description stays in the interpretation.

Strong means the idea's specific wording shows up in a confirmed "I want to build this" answer and in a confirmed "I am close to this" answer. Want answers are questions 16, 19, and 21, and a wrap-up pick whose excitement is 4 or higher. Close answers are questions 1, 2, 4, 5, 6, 12, 13, and 17, and the digital-interest scan in step 2. A category word such as software, health, business, market, or technology does not count. Up to three short citations name the question or the wrap-up pick.

Can build or learn is a gate, not a skill score. Section C, questions 7 through 11, is dropped. A job, a tool list, or years of experience do not raise the band. A firm-boundary line in question 23 that overlaps the idea caps the band at Weak. Unknown ability does not become Strong and does not become zero.

Moderate means they said they want to build it, or they are close to it, but not both. A clever idea with no lived proximity stays here. That is the class-project cap.

Weak means a firm boundary matches, or the founder's own wrap-up rating for the match is below 4 and there is no stronger want.

Insufficient means there is nothing confirmed to grade. The file is missing, shorter than a real answer, or only the placeholder `Testing`. Zach's file is a real answer, so his band follows the same overlap rules. Lines tagged Confirm, Inferred, Fill in, Pattern, or Said are dropped. The step 3 discovery report is dropped. Question 3, time and money already spent, does not grade the idea by itself. No specific overlap is Insufficient, not a low number.

These bands are not the alignment labels in [Paul_Step_2_Alignment_Finder.md](Paul_Step_2_Alignment_Finder.md) and not a rank by market size.

## 16. Product-market fit grade

One band per idea. It is evidence that a specific user wants this, capped by the weakest of three material categories: people want this, it can be built, and the cost path is known. An unknown category stays Insufficient. The three categories are not separate response fields. The response shows the capped band and a basis.

People want this only with a recruited user, a workaround a specific user already uses, or a later result such as users who would be very disappointed without it. Founder questionnaires are not that evidence. Census establishment counts are not that evidence. A Census-only finding cannot produce Strong. The idea routes do not call Census.

On the current idea chat, the only source is the three questionnaires, so `productMarketFit.band` is Insufficient for every generated idea. `IdeaGrader.marketFit` can return a higher band when a caller passes customer evidence and all three categories are known. No route does that yet. The questionnaire basis says the answers show what the founders want to work on, that a customer wanting this is still unknown, that growth has not been seen, that cost, runway, and margin are unknown, and that talking to users and trying a small version is the next step. That work does not raise the band. The founders still decide. The Census, unknown-category, and capped bases still say a grade does not record `verification_status` and does not authorize `ADVANCE`.

The band does not change `verification_status`. It does not authorize `ADVANCE`. Founders still decide. The dashboard shows the short name as a heading and one line each for Nick, Paul, and Zach: who wants this, who is close to it, and who has ruled it out. A closing line says whether the group fits, and another says whether a customer has asked for it. For us and Market stay on the response. They are section 17.

## 17. For us and Market

For us is one band for the three founders together. It is computed from the Nick, Paul, and Zach bands. It does not re-read the questionnaires and it does not change product-market fit.

Strong means at least two founders are Strong and none are Weak. Moderate means at least two are Moderate or Strong, fewer than two are Strong, and none are Weak. Weak means any founder is Weak. A firm boundary and a mild pull are both Weak, and either one blocks a good group fit. Insufficient means fewer than two founders have a confirmed fit. A single Strong or Moderate stays Insufficient.

Citations are at most three, taken from the founders who determined the band. A firm-boundary cite comes before a mild cite. One founder's mild lines do not fill the cap ahead of another founder's boundary. Insufficient has none.

Market is sourced market structure. On idea chat it is Insufficient: the questionnaires are not a market, and Census is not called. That basis is not the product-market fit basis. `IdeaGrader.marketFit` stays the product-market fit helper. Market does not change product-market fit, `verification_status`, or who may record `ADVANCE`.
