import argparse
import json
import os
import re
from pathlib import Path


SCRIPT_DIR = Path(__file__).resolve().parent
DEFAULT_MANIFEST = SCRIPT_DIR.parent / "database" / "realistic-content" / "placement-listening-manifest.json"
DEFAULT_OUTPUT = SCRIPT_DIR.parent / "database" / "seed-placement-bank.sql"

LEVELS = ("A1", "A2", "B1", "B2", "C1", "C2")
SKILLS = ("VOCABULARY", "GRAMMAR", "READING", "LISTENING")
QUESTION_TYPE = "MULTIPLE_CHOICE"
ITEMS_PER_CELL = 3
EXPECTED_CELLS = ITEMS_PER_CELL * len(SKILLS) * len(LEVELS)

COURSE_NAME = "Learne Placement Assessment Bank"
COURSE_DESCRIPTION = (
    "Approved placement item bank for the fixed 72-item assessment: "
    "Vocabulary, Grammar, Reading, and Listening across A1-C2."
)
COURSE_TYPE = "COMPREHENSIVE"
COURSE_LEVEL = "A1-C2"
TOPIC_NAME = "Placement Question Bank"
TOPIC_DESCRIPTION = "Approved, objectively gradable placement items. Presentations and answer keys are not exposed."
TEACHER_EMAIL = "doan.thu.trang@learne.local"
OWNER_EMAIL_ENV = "PLACEMENT_SEED_OWNER_EMAIL"
MANAGED_AUDIO_PREFIX = "learne/listening-audio/"

MIN_LISTENING_WORDS = {
    "A1": 35,
    "A2": 60,
    "B1": 90,
    "B2": 120,
    "C1": 150,
    "C2": 180,
}
MIN_READING_WORDS = {
    "A1": 14,
    "A2": 25,
    "B1": 55,
    "B2": 75,
    "C1": 90,
    "C2": 95,
}

MANAGED_AUDIO_PUBLIC_ID = re.compile(r"^learne/listening-audio/[A-Za-z0-9_-]+$")


def _q(text, knowledge_point, options, answer, explanation):
    return {
        "questionText": text,
        "knowledgePoint": knowledge_point,
        "options": options,
        "answer": answer,
        "explanation": explanation,
    }


CELLS = {
    ("VOCABULARY", "A1"): [
        _q(
            "Tom is thirsty. He wants a glass of ___.",
            "Everyday needs: drinks",
            ("water", "bread", "chair", "shoe"),
            0,
            "Thirsty people need a drink, so 'water' completes the sentence.",
        ),
        _q(
            "The opposite of 'hot' is ___.",
            "Basic adjectives: temperature",
            ("cold", "warm", "fast", "new"),
            0,
            "'Cold' is the direct opposite of 'hot'.",
        ),
        _q(
            "We sleep in a ___ at night.",
            "Home objects",
            ("bed", "table", "plate", "door"),
            0,
            "A bed is the piece of furniture used for sleeping.",
        ),
    ],
    ("VOCABULARY", "A2"): [
        _q(
            "The train was delayed, so we arrived ___ for the meeting.",
            "Travel and punctuality adverbs",
            ("late", "early", "ready", "quiet"),
            0,
            "A delay causes a later arrival, so 'late' is the correct adverb.",
        ),
        _q(
            "Please ___ the form and return it to the office.",
            "Office and administration verbs",
            ("complete", "carry", "climb", "borrow"),
            0,
            "You complete a form by filling in the required information.",
        ),
        _q(
            "This soup tastes very ___. Could you pass the salt?",
            "Food adjectives",
            ("bland", "spicy", "sweet", "sour"),
            0,
            "A soup that needs salt lacks flavour, so it is 'bland'.",
        ),
    ],
    ("VOCABULARY", "B1"): [
        _q(
            "The company decided to ___ the launch until the software was stable.",
            "Project vocabulary: scheduling",
            ("postpone", "cancel", "attend", "reduce"),
            0,
            "'Postpone' means move to a later time, which fits 'until the software was stable'.",
        ),
        _q(
            "Her explanation was so ___ that everyone understood the new policy.",
            "Clarity adjectives",
            ("straightforward", "accidental", "temporary", "expensive"),
            0,
            "An explanation that everyone understands is 'straightforward'.",
        ),
        _q(
            "You should ___ your receipts in case you need to claim expenses.",
            "Administrative verbs",
            ("retain", "detain", "remain", "contain"),
            0,
            "'Retain' means keep, which is what you do with receipts for an expense claim.",
        ),
    ],
    ("VOCABULARY", "B2"): [
        _q(
            "The report's conclusions are ___ by the data, which makes the recommendations persuasive.",
            "Evidence evaluation",
            ("corroborated", "contradicted", "constrained", "concealed"),
            0,
            "'Corroborated' means supported by evidence, matching the persuasive effect described.",
        ),
        _q(
            "Rather than address the underlying cause, the policy merely ___ the symptoms.",
            "Policy verbs",
            ("alleviates", "inaugurates", "allocates", "anticipates"),
            0,
            "'Alleviates' means makes less severe; a policy can ease symptoms without curing the cause.",
        ),
        _q(
            "The committee reached a ___ decision; no member objected.",
            "Consensus vocabulary",
            ("unanimous", "ambiguous", "arbitrary", "optional"),
            0,
            "A decision with no objections is 'unanimous'.",
        ),
    ],
    ("VOCABULARY", "C1"): [
        _q(
            "The author's argument is ___: it assumes precisely what it sets out to prove.",
            "Argument fallacies",
            ("circular", "meticulous", "equivocal", "tentative"),
            0,
            "An argument that assumes its conclusion is 'circular'.",
        ),
        _q(
            "Far from being ___, the reforms were carefully sequenced to avoid disruption.",
            "Nuanced evaluation",
            ("impetuous", "inevitable", "transparent", "coherent"),
            0,
            "'Far from being impetuous' contrasts rash action with careful sequencing.",
        ),
        _q(
            "The minister's remarks were deliberately ___, allowing both sides to claim support.",
            "Ambiguity in discourse",
            ("equivocal", "explicit", "vehement", "candid"),
            0,
            "'Equivocal' remarks are open to more than one interpretation.",
        ),
    ],
    ("VOCABULARY", "C2"): [
        _q(
            "The proposal was criticized as ___ because it proposed a remedy whose costs exceeded the harm it addressed.",
            "Policy critique: proportionality",
            ("disproportionate", "inscrutable", "irreproachable", "indispensable"),
            0,
            "'Disproportionate' describes a remedy whose cost is out of proportion to the harm.",
        ),
        _q(
            "Her prose is ___ rather than ornamental; every clause advances the argument.",
            "Style: economy of expression",
            ("lapidary", "labyrinthine", "lugubrious", "lascivious"),
            0,
            "'Lapidary' style is concise and polished, contrasting with merely ornamental prose.",
        ),
        _q(
            "The historian resists ___ readings, insisting that contingencies shaped the outcome as much as structural forces.",
            "Historiographical interpretation",
            ("teleological", "tautological", "taxonomic", "typological"),
            0,
            "A 'teleological' reading explains events as directed toward an end, which the historian rejects.",
        ),
    ],
    ("GRAMMAR", "A1"): [
        _q(
            "She ___ coffee every morning.",
            "Present simple: third person",
            ("drinks", "drink", "drinking", "drank"),
            0,
            "With 'she' in the present simple, the verb takes -s: 'drinks'.",
        ),
        _q(
            "There ___ two books on the table.",
            "There is/are agreement",
            ("are", "is", "be", "am"),
            0,
            "'Two books' is plural, so 'there are' is required.",
        ),
        _q(
            "We ___ to school by bus every day.",
            "Present simple: first person plural",
            ("go", "goes", "going", "went"),
            0,
            "With 'we' in the present simple, the base verb 'go' is correct.",
        ),
    ],
    ("GRAMMAR", "A2"): [
        _q(
            "We ___ to the beach last weekend.",
            "Past simple: irregular verbs",
            ("went", "go", "going", "gone"),
            0,
            "'Last weekend' requires the past simple form 'went'.",
        ),
        _q(
            "This is ___ interesting book I have read.",
            "Superlatives",
            ("the most", "most", "the more", "more"),
            0,
            "The superlative of a multi-syllable adjective is 'the most interesting'.",
        ),
        _q(
            "If it rains tomorrow, we ___ at home.",
            "First conditional",
            ("will stay", "stayed", "would stay", "stay"),
            0,
            "The first conditional uses 'if + present' with 'will + verb'.",
        ),
    ],
    ("GRAMMAR", "B1"): [
        _q(
            "By the time we arrived, the film ___.",
            "Past perfect ordering",
            ("had already started", "already started", "has already started", "was already starting"),
            0,
            "The past perfect marks the earlier of two past events.",
        ),
        _q(
            "She asked me whether I ___ finished the report.",
            "Reported speech: tense shift",
            ("had", "have", "will", "did"),
            0,
            "After a past reporting verb, present perfect shifts to past perfect.",
        ),
        _q(
            "The instructions were not clear, ___?",
            "Question tags: negative main clause",
            ("were they", "weren't they", "did they", "didn't they"),
            0,
            "A negative statement takes a positive tag, and the auxiliary is 'were'.",
        ),
    ],
    ("GRAMMAR", "B2"): [
        _q(
            "Had the committee acted sooner, the crisis ___ avoided.",
            "Third conditional: inversion",
            ("could have been", "could be", "can have been", "would avoid"),
            0,
            "'Had + subject + past participle' introduces a past counterfactual, completed by 'could have been'.",
        ),
        _q(
            "The new policy requires that every application ___ independently verified.",
            "Subjunctive after require",
            ("be", "is", "will be", "was"),
            0,
            "The mandative subjunctive after 'requires that' uses the base form 'be'.",
        ),
        _q(
            "Not until the results were replicated ___ the claim accepted.",
            "Negative inversion",
            ("was", "were", "has", "did"),
            0,
            "'Not until ...' triggers inversion; the singular subject 'the claim' takes 'was'.",
        ),
    ],
    ("GRAMMAR", "C1"): [
        _q(
            "___ more carefully, the experiment might have produced different results.",
            "Inverted conditionals: past",
            ("Had it been designed", "Were it designed", "If it is designed", "Should it be designed"),
            0,
            "'Had it been designed' is an inverted third conditional form.",
        ),
        _q(
            "The proposal, ___ merits are widely acknowledged, remains financially unviable.",
            "Non-defining relative clauses",
            ("whose", "which", "that", "of which"),
            0,
            "'Whose' marks possession: the proposal's merits.",
        ),
        _q(
            "It is essential that the report ___ before the deadline.",
            "Mandative subjunctive",
            ("be submitted", "is submitted", "will be submitted", "submits"),
            0,
            "The mandative subjunctive after 'essential that' uses 'be submitted'.",
        ),
    ],
    ("GRAMMAR", "C2"): [
        _q(
            "Seldom ___ a speaker commanded such sustained attention.",
            "Negative inversion: present perfect",
            ("has", "had", "does", "did"),
            0,
            "'Seldom' triggers inversion; the present perfect with 'commanded' requires 'has'.",
        ),
        _q(
            "The theory would be more compelling ___ its central terms defined with greater precision.",
            "Counterfactual subjunctive",
            ("were", "if", "was", "should"),
            0,
            "'Were its central terms defined' is a reduced counterfactual conditional.",
        ),
        _q(
            "___ the criticism, the study's methodology remains unusually rigorous.",
            "Concessive prepositions",
            ("Notwithstanding", "Despite of", "Although", "However"),
            0,
            "'Notwithstanding' is a preposition that can directly take the noun phrase 'the criticism'.",
        ),
    ],
    ("READING", "A1"): [
        _q(
            "Read the passage:\n\nAnna gets up at six. She eats bread and drinks tea. Then she walks to school with her sister.\n\nWhat does Anna drink?",
            "Short passage: daily routine",
            ("tea", "coffee", "milk", "water"),
            0,
            "The passage says Anna drinks tea.",
        ),
        _q(
            "Read the passage:\n\nThe shop is closed on Sunday. It opens again on Monday at nine o'clock.\n\nWhen does the shop open again?",
            "Short passage: opening times",
            ("Monday at nine o'clock", "Sunday at nine o'clock", "Monday at six o'clock", "Sunday at six o'clock"),
            0,
            "The passage states that the shop opens again on Monday at nine.",
        ),
        _q(
            "Read the passage:\n\nBen wants a new bike. It costs fifty dollars. He has thirty dollars, so he will save for two weeks.\n\nHow much more money does Ben need?",
            "Short passage: simple arithmetic",
            ("twenty dollars", "thirty dollars", "fifty dollars", "eighty dollars"),
            0,
            "Fifty dollars minus thirty dollars leaves twenty dollars to save.",
        ),
    ],
    ("READING", "A2"): [
        _q(
            "Read the notice:\n\nNotice: The swimming pool will be closed for repairs from 3 to 7 June. Members may use the pool at the North Sports Centre during this time. Please bring your membership card.\n\nWhat should members bring to the North Sports Centre?",
            "Notices: membership rules",
            ("their membership card", "a towel", "a repair form", "a guest pass"),
            0,
            "The notice asks members to bring their membership card.",
        ),
        _q(
            "Read the email:\n\nHi Leo, the meeting on Tuesday has moved to 2 p.m. because the manager is travelling in the morning. Can you send the agenda before lunch? Thanks. Sara\n\nWhy was the meeting moved?",
            "Emails: reason and request",
            ("the manager is travelling in the morning", "Sara is on holiday", "the room is unavailable", "the agenda is late"),
            0,
            "Sara says the meeting moved because the manager is travelling in the morning.",
        ),
        _q(
            "Read the information:\n\nThe city library now lends tools as well as books. You can borrow a drill for one week. Late returns cost two dollars per day.\n\nHow long can you keep a drill?",
            "Community services: borrowing",
            ("one week", "two days", "one month", "two hours"),
            0,
            "The text says a drill can be borrowed for one week.",
        ),
    ],
    ("READING", "B1"): [
        _q(
            "Read the article excerpt:\n\nA community garden project has been delayed because its grant application is still under review. The volunteers had planned to buy raised beds and a water tank this spring, but the money has not arrived. Instead of waiting, they asked local residents for spare plants and used donated wood to build four small beds. The coordinator says the garden will open this summer with fewer facilities than planned, but she expects the grant decision in the autumn. If the funding is approved, the group will add the water tank before winter.\n\nWhy did the volunteers use donated plants?",
            "Article: cause and effect",
            ("the grant money had not arrived", "the garden was already finished", "local residents complained", "the water tank was too large"),
            0,
            "The article says the grant had not arrived, so the volunteers asked for spare plants instead.",
        ),
        _q(
            "Read the workplace memo:\n\nFrom next month, the company will trial remote work for two days per week. Team leaders will decide which days each team uses so that client support remains available. The trial will run for three months. At the end of the trial, managers will review productivity and staff feedback before deciding whether to continue the arrangement.\n\nWhat will happen after three months?",
            "Workplace memo: policy conditions",
            ("managers will review the trial", "remote work will end immediately", "client support will close", "team leaders will resign"),
            0,
            "The memo says managers will review productivity and feedback at the end of the three-month trial.",
        ),
        _q(
            "Read the travel article:\n\nVisiting the coastal town in November has clear advantages. Accommodation is much cheaper than in summer, and the beaches are almost empty. However, several restaurants close for the season, and the small museum opens only at weekends. The town's annual food festival takes place in October, so November visitors miss it. For travellers who value quiet walks over nightlife, the trade-off may still be worthwhile.\n\nWhat is one disadvantage of visiting in November?",
            "Travel writing: contrast",
            ("some restaurants are closed", "the beaches are crowded", "accommodation is expensive", "the museum is always open"),
            0,
            "The article says several restaurants close for the season in November.",
        ),
    ],
    ("READING", "B2"): [
        _q(
            "Read the research summary:\n\nA six-month trial of a four-day working week at a software company found that output remained stable while reported stress fell. Employees used the extra day for appointments, care responsibilities, and rest. The researchers caution that the results may not transfer to all sectors. Client-facing teams, in particular, struggled to cover five days of enquiries without hiring additional staff, and some managers reported difficulty coordinating handovers. The authors conclude that shorter weeks can improve wellbeing, but only where scheduling and coverage are redesigned rather than simply compressed.\n\nWhat limitation did the researchers identify?",
            "Research reporting: limitations",
            ("scheduling difficulties for client-facing teams", "a fall in output", "higher staff turnover", "longer working days for all teams"),
            0,
            "The summary states that client-facing teams struggled to cover five days of enquiries.",
        ),
        _q(
            "Read the essay excerpt:\n\nThe debate about automation often assumes that replacing routine tasks must either destroy good jobs or liberate workers from drudgery. Neither outcome is automatic. When routine tasks are removed, the remaining work tends to demand judgement, communication, and problem-solving. Whether that change improves job quality depends less on the technology itself than on whether employers invest in training and redesign roles so that workers can exercise those capabilities. Without such investment, automation can narrow jobs while increasing surveillance; with it, the same technology can make work more skilled and more satisfying.\n\nWhat determines whether automation improves job quality, according to the author?",
            "Argument: conditional claim",
            ("employer investment in training and role design", "the speed of the technology", "the number of routine tasks", "the age of the workforce"),
            0,
            "The author says the outcome depends on investment in training and role redesign.",
        ),
        _q(
            "Read the news report:\n\nThe city's congestion charge has reduced traffic in the central zone by 18 per cent in its first year, according to transport officials. Retail sales in the zone have remained broadly stable, contrary to warnings from business groups. Critics, however, argue that the charge places a disproportionate burden on low-income drivers who cannot afford to live near public transport. Officials say revenue will fund bus improvements, but the first new routes are not expected until next year.\n\nWhat concern do critics raise?",
            "News: competing claims",
            ("the charge is unfair to low-income drivers", "traffic has increased", "retail sales have collapsed", "bus routes are too frequent"),
            0,
            "Critics say the charge burdens low-income drivers who lack nearby public transport.",
        ),
    ],
    ("READING", "C1"): [
        _q(
            "Read the academic passage:\n\nThe degrowth debate is often portrayed as a quarrel about whether economies should stop growing. That framing obscures the more defensible claim advanced by many of its proponents: that GDP is an inadequate measure of prosperity because it counts throughput while ignoring distribution and ecological cost. Critics respond that degrowth would impose austerity on the poor, yet this objection assumes that the alternative is equitable growth, an assumption the evidence does not secure. The disagreement, properly understood, concerns which variables should govern policy rather than whether prosperity is desirable. Once that is conceded, the debate becomes less a contest between growth and its enemies than an argument about the metrics by which success is recognised.\n\nWhat is the author's main point?",
            "Academic prose: thesis",
            ("the dispute concerns what should be measured, not ultimate goals", "degrowth would certainly cause austerity", "GDP is the best measure of prosperity", "economic growth should be abandoned immediately"),
            0,
            "The author says the disagreement concerns which variables govern policy rather than whether prosperity is desirable.",
        ),
        _q(
            "Read the policy passage:\n\nMuseums facing repatriation claims often retreat to legal title, noting that objects were acquired under the laws of the time. This defence is legally intelligible but ethically incomplete, because legality and legitimacy are not identical. A more productive approach begins with provenance research: establishing how an object left its country of origin, whether export was lawful, and what the source community now requests. Such research does not predetermine restitution, but it changes the terms of negotiation. Museums that have undertaken it report that returning some objects can deepen rather than diminish their collections, since source communities often lend other works and collaborate on exhibitions.\n\nWhat does the author recommend?",
            "Cultural policy: recommendation",
            ("conduct provenance research before negotiating", "rely exclusively on legal title", "refuse all repatriation claims", "return every contested object without review"),
            0,
            "The author recommends beginning with provenance research before negotiation.",
        ),
        _q(
            "Read the commentary:\n\nPeer review is usually defended on the grounds that anonymity protects junior reviewers from retaliation and encourages candour. Both benefits are real, but they coexist with a cost: anonymity also shelters reviewers who are careless, hostile, or motivated by rivalry. Signing reviews might improve tone, yet it could discourage honest criticism from those who fear reprisal. The more promising reform is not to abolish anonymity but to publish reviews alongside author responses, so that readers can judge the substance of an exchange. This preserves candour while creating accountability through transparency rather than exposure.\n\nWhat trade-off does the author describe?",
            "Institutional design: trade-offs",
            ("anonymity protects candour but can shelter hostility", "signing reviews guarantees fairness", "publishing reviews removes all bias", "junior reviewers should not review at all"),
            0,
            "The author balances the candour that anonymity protects against the hostility it can shelter.",
        ),
    ],
    ("READING", "C2"): [
        _q(
            "Read the jurisprudential passage:\n\nOriginalism presents itself as a constraint on judicial discretion: judges should enforce the public meaning of constitutional text rather than their own preferences. Yet the method cannot avoid construction. Someone must decide whether a clause's meaning is fixed at ratification, how broadly its terms apply to unforeseen technology, and which of several historically attested understandings is authoritative. Living constitutionalism, for its part, presents itself as an adaptive alternative, but its appeal to evolving values supplies no criterion for distinguishing principled development from judicial invention. The two camps therefore differ less in whether they rely on normative premises than in which premises they are willing to avow. A candid jurisprudence would make those commitments explicit and defend them politically rather than pretend that interpretation alone can generate them.\n\nWhat is the author's position?",
            "Legal theory: critique",
            ("both approaches rely on normative premises they do not fully acknowledge", "originalism is entirely free of discretion", "living constitutionalism has a precise decision rule", "judges should abandon constitutional interpretation"),
            0,
            "The author argues both camps rely on normative premises, differing in which they avow.",
        ),
        _q(
            "Read the science commentary:\n\nMachine-learning models are increasingly described as discovering scientific knowledge because they predict outcomes with remarkable accuracy. Prediction, however, is not explanation. A model may exploit a spurious correlation that holds in the training data and fail under intervention, and its internal representations may have no causal interpretation. The authors do not deny that such models can generate useful hypotheses; their point is that a hypothesis becomes scientific knowledge only when it survives experimental test and is integrated into a causal account. Equating predictive performance with understanding therefore risks confusing an instrument of discovery with the justification of a claim.\n\nWhat caution do the authors emphasise?",
            "Epistemology of science",
            ("predictive accuracy does not establish causal understanding", "machine learning cannot generate hypotheses", "experiments are no longer necessary", "spurious correlations are always harmless"),
            0,
            "The authors warn that prediction is not explanation and must be tested causally.",
        ),
        _q(
            "Read the translation-studies passage:\n\nThe opposition between fidelity and fluency is often presented as a choice between respect for the source and readability in the target language. This dichotomy misleads because fidelity is not a single standard. A translation may preserve propositional content while omitting the register that makes a text ironic, or reproduce stylistic elegance while losing the social markers that locate a speaker. What counts as faithful therefore depends on the purpose of the translation and the audience it addresses. A literal rendering can be accurate and yet misleading if it suppresses context that the original audience took for granted. Judging a translation requires specifying the function it is meant to serve, not invoking fidelity as though it settled the question.\n\nWhat does the author argue about fidelity?",
            "Translation theory: argument",
            ("it depends on purpose and audience rather than one fixed standard", "it always requires literal translation", "it is identical to fluency", "it can be measured without context"),
            0,
            "The author argues fidelity depends on purpose and audience, not a single standard.",
        ),
    ],
    ("LISTENING", "A1"): [
        _q(
            "Listen to the clip. Where does Kate work?",
            "Listening A1: workplace",
            ("in a bakery near the station", "in a school near the park", "in a hospital in the city", "in a cafe by the river"),
            0,
            "Kate says she works in a small bakery near the station.",
        ),
        _q(
            "Listen to the clip. What time does Kate start work?",
            "Listening A1: time",
            ("seven in the morning", "three in the afternoon", "eight in the morning", "nine in the evening"),
            0,
            "Kate says she starts work at seven in the morning.",
        ),
        _q(
            "Listen to the clip. Why does Kate walk to work?",
            "Listening A1: reason",
            ("her flat is close", "the bus is always late", "she enjoys the rain", "the bakery is far away"),
            0,
            "Kate explains that she walks because her flat is close.",
        ),
    ],
    ("LISTENING", "A2"): [
        _q(
            "Listen to the announcement. How long is the train delayed?",
            "Listening A2: announcements",
            ("twenty minutes", "fifteen minutes", "thirty minutes", "ten minutes"),
            0,
            "The announcement says the train is delayed by twenty minutes.",
        ),
        _q(
            "Listen to the announcement. Which platform will the train leave from?",
            "Listening A2: platform change",
            ("platform six", "platform two", "platform nine", "platform five"),
            0,
            "The train will now leave from platform six instead of platform two.",
        ),
        _q(
            "Listen to the announcement. Where should passengers for Bath change?",
            "Listening A2: connections",
            ("Bristol Temple Meads", "Reading", "Bath Spa", "London"),
            0,
            "Passengers travelling to Bath should change at Bristol Temple Meads.",
        ),
    ],
    ("LISTENING", "B1"): [
        _q(
            "Listen to the voicemail. Why is Priya calling?",
            "Listening B1: voicemail purpose",
            ("to explain a schedule change", "to cancel the presentation", "to ask about a holiday", "to order a printer"),
            0,
            "Priya calls about moving Thursday's client presentation from ten to two.",
        ),
        _q(
            "Listen to the voicemail. What does Priya ask Daniel to do?",
            "Listening B1: task detail",
            ("update the budget section", "check the images with marketing", "book a meeting room", "repair the printer"),
            0,
            "Priya asks Daniel to update the budget section before lunch.",
        ),
        _q(
            "Listen to the voicemail. What problem affects the presentation?",
            "Listening B1: problem",
            ("the printer is broken", "the projector is missing", "the client is late", "the room is closed"),
            0,
            "Priya says the printer is broken, so they will use the large screen.",
        ),
    ],
    ("LISTENING", "B2"): [
        _q(
            "Listen to the podcast. What is the main subject?",
            "Listening B2: topic",
            ("a new riverside park", "a revision of housing law", "a cycling race", "flood insurance"),
            0,
            "The podcast examines the city's new riverside park.",
        ),
        _q(
            "Listen to the podcast. What criticism is mentioned?",
            "Listening B2: criticism",
            ("the park was built on land zoned for affordable housing", "the cycle route was too expensive", "the wetland was poorly designed", "the park is too small"),
            0,
            "The park was built on land that had been zoned for affordable housing.",
        ),
        _q(
            "Listen to the podcast. According to Maya Chen, what is the real test?",
            "Listening B2: expert claim",
            ("whether the neighbourhood remains affordable", "how many people visit in the first year", "how long the cycle route is", "how large the wetland is"),
            0,
            "Maya Chen says the real test is whether the surrounding neighbourhood remains affordable.",
        ),
    ],
    ("LISTENING", "C1"): [
        _q(
            "Listen to the seminar. What assumption does the speaker challenge?",
            "Listening C1: thesis",
            ("that procrastination is only a time-management failure", "that procrastination is always harmful", "that deadlines never help", "that students procrastinate more than workers"),
            0,
            "The speaker challenges the assumption that procrastination is simply a failure of time management.",
        ),
        _q(
            "Listen to the seminar. What did the study find about self-forgiveness?",
            "Listening C1: evidence",
            ("it reduced later delay", "it increased anxiety", "it had no effect", "it improved planning"),
            0,
            "Students who forgave themselves were less likely to delay the next task.",
        ),
        _q(
            "Listen to the seminar. What is the speaker's practical conclusion?",
            "Listening C1: implication",
            ("support should address emotions as well as schedules", "deadlines should be removed", "students need stricter rules", "self-forgiveness replaces planning"),
            0,
            "The speaker concludes that effective support may need to discuss fear and self-criticism, not just calendars.",
        ),
    ],
    ("LISTENING", "C2"): [
        _q(
            "Listen to the talk. Which distinction does the speaker say is insufficient?",
            "Listening C2: argument structure",
            ("fairness through unawareness versus outcome correction", "accuracy versus speed", "public versus private models", "credit versus insurance"),
            0,
            "The speaker says the familiar distinction between fairness through unawareness and outcome correction is insufficient.",
        ),
        _q(
            "Listen to the talk. What can auditing realistically accomplish?",
            "Listening C2: scope of audit",
            ("make trade-offs explicit and contestable", "eliminate all bias", "prove that a model is just", "replace human judgment"),
            0,
            "Auditing can make the choice explicit, document trade-offs, and create a record communities can contest.",
        ),
        _q(
            "Listen to the talk. What does the speaker identify as a limitation of explainability enthusiasm?",
            "Listening C2: critique",
            ("it stops at the model's internal logic", "it is too expensive", "it reveals trade secrets", "it slows lending"),
            0,
            "The speaker worries that explainability often stops at internal model logic rather than institutional choices.",
        ),
    ],
}


def _require(condition, message):
    if not condition:
        raise ValueError(message)


def load_listening_items(path=DEFAULT_MANIFEST):
    manifest_path = Path(path)
    data = json.loads(manifest_path.read_text(encoding="utf-8"))
    items = data.get("items")
    _require(isinstance(items, list), "placement listening manifest items must be a list")
    _require(len(items) == len(LEVELS), f"placement listening manifest must contain {len(LEVELS)} clips")
    for item in items:
        for key in ("id", "courseLevel", "voice", "fileName", "transcript"):
            _require(item.get(key), f"placement listening item {item.get('id', '?')} missing {key}")
    return data


def _audio_by_level(items):
    _require(isinstance(items, list), "listening items must be a list")
    by_level = {}
    for item in items:
        level = item.get("courseLevel")
        _require(level in LEVELS, f"unsupported listening level {level!r}")
        _require(level not in by_level, f"duplicate listening clip for {level}")
        public_id = item.get("audioPublicId") or ""
        audio_url = item.get("audioUrl") or ""
        _require(public_id, f"listening {level} is missing an uploaded audio public ID")
        _require(audio_url, f"listening {level} is missing an uploaded audio URL")
        _require(
            MANAGED_AUDIO_PUBLIC_ID.match(public_id),
            f"listening {level} audio must be managed under {MANAGED_AUDIO_PREFIX}",
        )
        _require(
            audio_url.startswith("https://res.cloudinary.com/"),
            f"listening {level} audio URL must be an HTTPS Cloudinary URL",
        )
        words = len(item["transcript"].split())
        _require(
            words >= MIN_LISTENING_WORDS[level],
            f"listening {level} transcript is too short for its level: {words} words",
        )
        by_level[level] = item
    missing = [level for level in LEVELS if level not in by_level]
    _require(not missing, f"missing listening clips for: {', '.join(missing)}")
    return by_level


def build_lessons(listening_items):
    audio_by_level = _audio_by_level(listening_items)
    lessons = []
    order_index = 0
    option_cursor = 0
    for skill in SKILLS:
        for level in LEVELS:
            order_index += 1
            audio = audio_by_level.get(level, {}) if skill == "LISTENING" else {}
            questions = []
            source_items = CELLS.get((skill, level))
            _require(
                source_items is not None,
                f"missing placement fixture content for {skill} {level} cell; add exactly "
                f"{ITEMS_PER_CELL} authored items to CELLS",
            )
            for question_index, source in enumerate(source_items, start=1):
                # Rotate option order deterministically so the correct answer is not always the first
                # option. Authors keep writing the intended answer at index 0; presentation rotates.
                rotation = option_cursor % len(source["options"])
                rotated_options = source["options"][rotation:] + source["options"][:rotation]
                correct_index = (source["answer"] - rotation) % len(source["options"])
                correct_text = rotated_options[correct_index]
                option_cursor += 1
                questions.append(
                    {
                        "type": QUESTION_TYPE,
                        "questionText": source["questionText"],
                        "explanation": source["explanation"],
                        "correctAnswer": correct_text,
                        "knowledgePoint": source["knowledgePoint"],
                        "skillType": skill,
                        "cefrLevel": level,
                        "orderIndex": question_index,
                        "difficulty": None,
                        "xpReward": 0,
                        "audioPublicId": audio.get("audioPublicId"),
                        "options": [
                            {"text": text, "correct": index == correct_index, "orderIndex": index + 1}
                            for index, text in enumerate(rotated_options)
                        ],
                    }
                )
            lessons.append(
                {
                    "title": f"Placement {skill.title()} {level}",
                    "description": (
                        f"Indicative {level} {skill.lower()} items for the fixed 72-item placement assessment."
                    ),
                    "content": (
                        "Approved placement bank. Listening items use the approved managed audio stimulus; "
                        "transcripts and answer keys are not exposed to students."
                    ),
                    "skillType": skill,
                    "cefrLevel": level,
                    "orderIndex": order_index,
                    "audioUrl": audio.get("audioUrl"),
                    "audioPublicId": audio.get("audioPublicId"),
                    "questions": questions,
                }
            )
    validate_bank(lessons, listening_items)
    return lessons


def _passage_words(question_text):
    blocks = [block for block in question_text.split("\n\n") if block.strip()]
    if blocks and blocks[0].lower().startswith("read the"):
        blocks = blocks[1:]
    return len(" ".join(blocks[:-1]).split())


def validate_bank(bank, listening_items):
    _require(isinstance(bank, list), "placement bank must be a list of lessons")
    _audio_by_level(listening_items)
    by_cell = {}
    for lesson in bank:
        cell = (lesson.get("skillType"), lesson.get("cefrLevel"))
        _require(cell not in by_cell, f"duplicate placement lesson for {cell[0]} {cell[1]}")
        by_cell[cell] = lesson

    missing = [f"{skill} {level}" for skill in SKILLS for level in LEVELS if (skill, level) not in by_cell]
    _require(not missing, f"incomplete placement bank; missing cells: {', '.join(missing)}")

    titles = set()
    question_texts = set()
    for skill in SKILLS:
        for level in LEVELS:
            lesson = by_cell[(skill, level)]
            _require(lesson["skillType"] == skill, f"{skill} {level} lesson skill does not match its cell")
            _require(lesson["cefrLevel"] == level, f"{skill} {level} lesson level does not match its cell")
            _require(lesson["title"] not in titles, f"duplicate lesson title {lesson['title']}")
            titles.add(lesson["title"])
            questions = lesson.get("questions")
            _require(
                isinstance(questions, list) and len(questions) == ITEMS_PER_CELL,
                f"{skill} {level} must contain exactly {ITEMS_PER_CELL} questions; found "
                f"{len(questions) if isinstance(questions, list) else 'none'}",
            )
            for question in questions:
                _require(
                    question.get("type") == QUESTION_TYPE,
                    f"{skill} {level} question type must be {QUESTION_TYPE}",
                )
                _require(
                    question.get("skillType") == skill,
                    f"{skill} {level} question skill metadata does not match the owning lesson",
                )
                _require(
                    question.get("cefrLevel") == level,
                    f"{skill} {level} question level metadata does not match the owning lesson",
                )
                _require(
                    isinstance(question.get("knowledgePoint"), str) and question["knowledgePoint"].strip(),
                    f"{skill} {level} question is missing a knowledge point",
                )
                _require(
                    len(question["knowledgePoint"]) <= 255,
                    f"{skill} {level} knowledge point is too long",
                )
                _require(
                    question.get("questionText") not in question_texts,
                    f"duplicate placement question text in {skill} {level}",
                )
                question_texts.add(question.get("questionText"))
                options = question.get("options")
                _require(
                    isinstance(options, list) and len(options) == 4,
                    f"{skill} {level} question must have exactly four options",
                )
                option_texts = [option.get("text") for option in options]
                _require(
                    all(isinstance(text, str) and text.strip() for text in option_texts),
                    f"{skill} {level} option text must not be blank",
                )
                _require(
                    len(set(option_texts)) == len(option_texts),
                    f"{skill} {level} options must be distinct",
                )
                correct = [option for option in options if option.get("correct")]
                _require(
                    len(correct) == 1,
                    f"{skill} {level} question must have exactly one correct option",
                )
                _require(
                    question.get("correctAnswer") == correct[0]["text"],
                    f"{skill} {level} correctAnswer must match the correct option text",
                )
                _require(
                    isinstance(question.get("explanation"), str) and question["explanation"].strip(),
                    f"{skill} {level} question is missing its explanation",
                )
                if skill == "READING":
                    words = _passage_words(question["questionText"])
                    _require(
                        words >= MIN_READING_WORDS[level],
                        f"{skill} {level} reading passage is too short for its level: {words} words",
                    )
            if skill == "LISTENING":
                _require(
                    lesson.get("audioPublicId"),
                    f"{skill} {level} lesson is missing its uploaded audio",
                )
                _require(
                    lesson.get("audioUrl"),
                    f"{skill} {level} lesson is missing its uploaded audio URL",
                )
                _require(
                    MANAGED_AUDIO_PUBLIC_ID.match(lesson["audioPublicId"]),
                    f"{skill} {level} listening audio must be managed authorized media",
                )
                _require(
                    lesson["audioUrl"].startswith("https://res.cloudinary.com/"),
                    f"{skill} {level} listening audio must be a Cloudinary URL",
                )
                for question in questions:
                    _require(
                        question.get("audioPublicId") == lesson["audioPublicId"],
                        f"{skill} {level} question does not reference its lesson audio",
                    )
    return bank


def _payload(bank, listening_items, owner_email=None):
    _audio_by_level(listening_items)
    return {
        # Null means "resolve at apply time": an existing doan.thu.trang@learne.local teacher, then the
        # first active TEACHER, then the first active ADMIN. Set PLACEMENT_SEED_OWNER_EMAIL (or pass
        # owner_email) to pin an explicit owner instead.
        "ownerEmail": owner_email or None,
        "teacherEmail": TEACHER_EMAIL,
        "course": {
            "name": COURSE_NAME,
            "description": COURSE_DESCRIPTION,
            "type": COURSE_TYPE,
            "level": COURSE_LEVEL,
            "orderIndex": 0,
        },
        "topic": {
            "name": TOPIC_NAME,
            "description": TOPIC_DESCRIPTION,
            "orderIndex": 1,
        },
        "lessons": [
            {
                "title": lesson["title"],
                "description": lesson["description"],
                "content": lesson["content"],
                "skillType": lesson["skillType"],
                "orderIndex": lesson["orderIndex"],
                "audioUrl": lesson["audioUrl"],
                "audioPublicId": lesson["audioPublicId"],
                "questions": [
                    {
                        "type": question["type"],
                        "questionText": question["questionText"],
                        "explanation": question["explanation"],
                        "correctAnswer": question["correctAnswer"],
                        "knowledgePoint": question["knowledgePoint"],
                        "skillType": question["skillType"],
                        "cefrLevel": question["cefrLevel"],
                        "orderIndex": question["orderIndex"],
                        "difficulty": question["difficulty"],
                        "xpReward": question["xpReward"],
                        "options": question["options"],
                    }
                    for question in lesson["questions"]
                ],
            }
            for lesson in bank
        ],
    }


SQL_TEMPLATE = """-- Placement assessment bank seed (additive, idempotent).
-- Generated by backend/scripts/build_placement_seed.py from the approved 24-cell fixture.
-- Owner resolution at apply time: explicit payload ownerEmail (PLACEMENT_SEED_OWNER_EMAIL) if set,
-- else the existing doan.thu.trang@learne.local teacher, else the first active TEACHER, else the
-- first active ADMIN. If none exists the block raises PLACEMENT_SEED_OWNER_MISSING; it never
-- fabricates a user.
-- Does not clear or reset business data. Apply inside the transaction below with
-- psql --set=ON_ERROR_STOP=1 so a failed postflight rolls the whole seed back.
BEGIN;

DO $placement_seed$
DECLARE
    v_payload JSONB := $placement_seed_payload$__PAYLOAD__$placement_seed_payload$::JSONB;
    v_course JSONB := v_payload->'course';
    v_topic JSONB := v_payload->'topic';
    v_lesson JSONB;
    v_question JSONB;
    v_option JSONB;
    v_teacher_id BIGINT;
    v_admin_id BIGINT;
    v_owner_email TEXT := NULLIF(v_payload->>'ownerEmail', '');
    v_course_id BIGINT;
    v_topic_id BIGINT;
    v_lesson_id BIGINT;
    v_question_id BIGINT;
    v_option_id BIGINT;
    v_lesson_count INT;
    v_cell_count INT;
    v_item_count INT;
    v_listening_count INT;
    v_option_violation_count INT;
BEGIN
    IF v_owner_email IS NOT NULL THEN
        -- An explicit owner is authoritative: never silently fall back to another user.
        SELECT id INTO v_teacher_id
        FROM users
        WHERE email = v_owner_email AND is_active
        ORDER BY id
        LIMIT 1;
        IF v_teacher_id IS NULL THEN
            RAISE EXCEPTION 'PLACEMENT_SEED_OWNER_MISSING: no active user has email %. Create/activate that user or unset PLACEMENT_SEED_OWNER_EMAIL.',
                v_owner_email;
        END IF;
    ELSE
        -- Environment-agnostic default: prefer the existing dev teacher, then any active teacher.
        SELECT id INTO v_teacher_id
        FROM users
        WHERE email = v_payload->>'teacherEmail' AND role = 'TEACHER' AND is_active
        ORDER BY id
        LIMIT 1;
        IF v_teacher_id IS NULL THEN
            SELECT id INTO v_teacher_id
            FROM users
            WHERE role = 'TEACHER' AND is_active
            ORDER BY id
            LIMIT 1;
        END IF;
    END IF;
    IF v_teacher_id IS NULL THEN
        SELECT id INTO v_teacher_id
        FROM users
        WHERE role = 'ADMIN' AND is_active
        ORDER BY id
        LIMIT 1;
    END IF;
    IF v_teacher_id IS NULL THEN
        -- Never fabricate an owner. Ops must create or activate one, or provide an explicit email.
        RAISE EXCEPTION 'PLACEMENT_SEED_OWNER_MISSING: no active TEACHER or ADMIN exists. Create/assign a placement bank owner or set PLACEMENT_SEED_OWNER_EMAIL.';
    END IF;

    SELECT id INTO v_admin_id
    FROM users
    WHERE role = 'ADMIN' AND is_active
    ORDER BY id
    LIMIT 1;
    IF v_admin_id IS NULL THEN
        RAISE EXCEPTION 'PLACEMENT_SEED_REVIEWER_MISSING: no active ADMIN exists to review the placement bank. Create/activate an admin first.';
    END IF;

    SELECT id INTO v_course_id
    FROM courses
    WHERE teacher_id = v_teacher_id AND name = v_course->>'name'
    ORDER BY id
    LIMIT 1;
    IF v_course_id IS NULL THEN
        INSERT INTO courses (teacher_id, name, description, type, level, order_index, status,
                             reviewed_by, reviewed_at, published_at, created_at, updated_at)
        VALUES (v_teacher_id, v_course->>'name', v_course->>'description', v_course->>'type',
                v_course->>'level', (v_course->>'orderIndex')::INT, 'APPROVED',
                v_admin_id, CURRENT_TIMESTAMP, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
        RETURNING id INTO v_course_id;
    ELSE
        UPDATE courses
        SET description = v_course->>'description',
            type = v_course->>'type',
            level = v_course->>'level',
            order_index = (v_course->>'orderIndex')::INT,
            status = 'APPROVED',
            rejection_reason = NULL,
            reviewed_by = v_admin_id,
            reviewed_at = COALESCE(reviewed_at, CURRENT_TIMESTAMP),
            -- Placement selection only requires approval, not publication. Leaving this null keeps
            -- the assessment bank out of the student catalog and student detail lookup.
            published_at = NULL,
            updated_at = CURRENT_TIMESTAMP
        WHERE id = v_course_id;
    END IF;

    SELECT id INTO v_topic_id
    FROM topics
    WHERE course_id = v_course_id AND name = v_topic->>'name'
    ORDER BY id
    LIMIT 1;
    IF v_topic_id IS NULL THEN
        INSERT INTO topics (course_id, name, description, order_index)
        VALUES (v_course_id, v_topic->>'name', v_topic->>'description', (v_topic->>'orderIndex')::INT)
        RETURNING id INTO v_topic_id;
    ELSE
        UPDATE topics
        SET description = v_topic->>'description',
            order_index = (v_topic->>'orderIndex')::INT
        WHERE id = v_topic_id;
    END IF;

    FOR v_lesson IN SELECT * FROM jsonb_array_elements(v_payload->'lessons') LOOP
        SELECT id INTO v_lesson_id
        FROM lessons
        WHERE topic_id = v_topic_id AND title = v_lesson->>'title'
        ORDER BY id
        LIMIT 1;

        IF v_lesson_id IS NULL THEN
            INSERT INTO lessons (topic_id, teacher_id, title, description, content, skill_type,
                                 audio_url, audio_public_id, order_index, xp_reward, is_locked,
                                 is_placement_test, status, reviewed_by, reviewed_at, published_at,
                                 created_at, updated_at)
            VALUES (v_topic_id, v_teacher_id, v_lesson->>'title', v_lesson->>'description',
                    v_lesson->>'content', v_lesson->>'skillType',
                    NULLIF(v_lesson->>'audioUrl', ''), NULLIF(v_lesson->>'audioPublicId', ''),
                    (v_lesson->>'orderIndex')::INT, 0, FALSE, TRUE, 'APPROVED',
                    v_admin_id, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
            RETURNING id INTO v_lesson_id;
        ELSE
            UPDATE lessons
            SET teacher_id = v_teacher_id,
                description = v_lesson->>'description',
                content = v_lesson->>'content',
                skill_type = v_lesson->>'skillType',
                audio_url = NULLIF(v_lesson->>'audioUrl', ''),
                audio_public_id = NULLIF(v_lesson->>'audioPublicId', ''),
                order_index = (v_lesson->>'orderIndex')::INT,
                xp_reward = 0,
                is_locked = FALSE,
                is_placement_test = TRUE,
                status = 'APPROVED',
                rejection_reason = NULL,
                reviewed_by = v_admin_id,
                reviewed_at = COALESCE(reviewed_at, CURRENT_TIMESTAMP),
                published_at = COALESCE(published_at, CURRENT_TIMESTAMP),
                updated_at = CURRENT_TIMESTAMP
            WHERE id = v_lesson_id;
        END IF;

        FOR v_question IN SELECT * FROM jsonb_array_elements(v_lesson->'questions') LOOP
            SELECT id INTO v_question_id
            FROM questions
            WHERE lesson_id = v_lesson_id
              AND order_index = (v_question->>'orderIndex')::INT
            ORDER BY id
            LIMIT 1;

            IF v_question_id IS NULL THEN
                INSERT INTO questions (lesson_id, teacher_id, type, question_text, explanation,
                                       correct_answer, knowledge_point, skill_type, cefr_level,
                                       order_index, difficulty, xp_reward, status, reviewed_by,
                                       reviewed_at, created_at, updated_at)
                VALUES (v_lesson_id, v_teacher_id, v_question->>'type', v_question->>'questionText',
                        v_question->>'explanation', v_question->>'correctAnswer',
                        v_question->>'knowledgePoint', v_question->>'skillType',
                        v_question->>'cefrLevel', (v_question->>'orderIndex')::INT,
                        NULLIF(v_question->>'difficulty', ''), 0, 'APPROVED', v_admin_id,
                        CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                RETURNING id INTO v_question_id;
            ELSE
                UPDATE questions
                SET teacher_id = v_teacher_id,
                    type = v_question->>'type',
                    question_text = v_question->>'questionText',
                    explanation = v_question->>'explanation',
                    correct_answer = v_question->>'correctAnswer',
                    knowledge_point = v_question->>'knowledgePoint',
                    skill_type = v_question->>'skillType',
                    cefr_level = v_question->>'cefrLevel',
                    difficulty = NULLIF(v_question->>'difficulty', ''),
                    xp_reward = 0,
                    status = 'APPROVED',
                    rejection_reason = NULL,
                    reviewed_by = v_admin_id,
                    reviewed_at = COALESCE(reviewed_at, CURRENT_TIMESTAMP),
                    updated_at = CURRENT_TIMESTAMP
                WHERE id = v_question_id;
            END IF;

            FOR v_option IN SELECT * FROM jsonb_array_elements(v_question->'options') LOOP
                SELECT id INTO v_option_id
                FROM question_options
                WHERE question_id = v_question_id
                  AND order_index = (v_option->>'orderIndex')::INT
                ORDER BY id
                LIMIT 1;

                IF v_option_id IS NULL THEN
                    INSERT INTO question_options (question_id, option_text, is_correct, order_index, is_active)
                    VALUES (v_question_id, v_option->>'text', (v_option->>'correct')::BOOLEAN,
                            (v_option->>'orderIndex')::INT, TRUE);
                ELSE
                    UPDATE question_options
                    SET option_text = v_option->>'text',
                        is_correct = (v_option->>'correct')::BOOLEAN,
                        is_active = TRUE
                    WHERE id = v_option_id;
                END IF;
            END LOOP;

            -- The seed owns at most four active options per placement item. Extra rows left by an
            -- older seed are deactivated rather than deleted, preserving any historical references.
            UPDATE question_options
            SET is_active = FALSE
            WHERE question_id = v_question_id AND order_index > 4;
        END LOOP;

        -- Keep exactly three approved items per seeded lesson without deleting older rows.
        UPDATE questions
        SET status = 'HIDDEN'
        WHERE lesson_id = v_lesson_id AND order_index > 3 AND status <> 'HIDDEN';
    END LOOP;

    SELECT count(*) INTO v_lesson_count
    FROM lessons l
    JOIN topics t ON t.id = l.topic_id
    WHERE t.course_id = v_course_id
      AND l.is_placement_test = TRUE
      AND l.status = 'APPROVED';
    IF v_lesson_count <> 24 THEN
        RAISE EXCEPTION 'Placement seed postflight: expected 24 approved placement lessons, found %', v_lesson_count;
    END IF;

    SELECT count(*) INTO v_cell_count
    FROM (
        SELECT l.skill_type, q.cefr_level
        FROM questions q
        JOIN lessons l ON l.id = q.lesson_id
        JOIN topics t ON t.id = l.topic_id
        JOIN courses c ON c.id = t.course_id
        WHERE t.course_id = v_course_id
          AND c.status = 'APPROVED'
          AND l.is_placement_test = TRUE
          AND l.status = 'APPROVED'
          AND q.status = 'APPROVED'
          AND q.skill_type = l.skill_type
          AND q.skill_type IN ('VOCABULARY', 'GRAMMAR', 'READING', 'LISTENING')
          AND q.cefr_level IN ('A1', 'A2', 'B1', 'B2', 'C1', 'C2')
          AND q.knowledge_point IS NOT NULL
          AND btrim(q.knowledge_point) <> ''
        GROUP BY l.skill_type, q.cefr_level
        HAVING count(*) = 3
    ) cells;
    IF v_cell_count <> 24 THEN
        RAISE EXCEPTION 'Placement seed postflight: expected 24 complete skill/level cells, found %', v_cell_count;
    END IF;

    SELECT count(*) INTO v_item_count
    FROM questions q
    JOIN lessons l ON l.id = q.lesson_id
    JOIN topics t ON t.id = l.topic_id
    WHERE t.course_id = v_course_id
      AND l.is_placement_test = TRUE
      AND l.status = 'APPROVED'
      AND q.status = 'APPROVED';
    IF v_item_count <> 72 THEN
        RAISE EXCEPTION 'Placement seed postflight: expected 72 approved items, found %', v_item_count;
    END IF;

    -- Every seeded item must keep the answer-key invariant the placement bank promises: four active
    -- options, exactly one correct option, and correct_answer matching that option's text.
    SELECT count(*) INTO v_option_violation_count
    FROM questions q
    JOIN lessons l ON l.id = q.lesson_id
    JOIN topics t ON t.id = l.topic_id
    WHERE t.course_id = v_course_id
      AND l.is_placement_test = TRUE
      AND l.status = 'APPROVED'
      AND q.status = 'APPROVED'
      AND (
          (SELECT count(*) FROM question_options o
           WHERE o.question_id = q.id AND o.is_active) <> 4
          OR (SELECT count(*) FROM question_options o
              WHERE o.question_id = q.id AND o.is_active AND o.is_correct) <> 1
          OR q.correct_answer IS DISTINCT FROM (
              SELECT o.option_text FROM question_options o
              WHERE o.question_id = q.id AND o.is_active AND o.is_correct
              LIMIT 1)
      );
    IF v_option_violation_count <> 0 THEN
        RAISE EXCEPTION 'Placement seed postflight: % approved items violate the option/answer invariant',
            v_option_violation_count;
    END IF;

    SELECT count(*) INTO v_listening_count
    FROM lessons l
    JOIN topics t ON t.id = l.topic_id
    WHERE t.course_id = v_course_id
      AND l.is_placement_test = TRUE
      AND l.status = 'APPROVED'
      AND l.skill_type = 'LISTENING'
      AND COALESCE(l.audio_url, '') <> ''
      AND l.audio_public_id LIKE 'learne/listening-audio/%';
    IF v_listening_count <> 6 THEN
        RAISE EXCEPTION 'Placement seed postflight: expected 6 authorized listening clips, found %', v_listening_count;
    END IF;

    RAISE NOTICE 'Placement seed applied: course_id=%, 24 lessons, 72 approved items, 6 listening clips',
        v_course_id;
END $placement_seed$;

COMMIT;
"""


def render_sql(bank, listening_items, owner_email=None):
    validate_bank(bank, listening_items)
    payload = json.dumps(_payload(bank, listening_items, owner_email), ensure_ascii=True, sort_keys=True, indent=2)
    if "$placement_seed_payload$" in payload:
        raise ValueError("placement payload contains the SQL dollar-quote delimiter")
    return SQL_TEMPLATE.replace("__PAYLOAD__", payload)


def write_sql(bank, listening_items, output=DEFAULT_OUTPUT, owner_email=None):
    sql = render_sql(bank, listening_items, owner_email)
    output_path = Path(output)
    output_path.parent.mkdir(parents=True, exist_ok=True)
    output_path.write_text(sql, encoding="utf-8")
    return output_path


def parse_args():
    parser = argparse.ArgumentParser(description="Build the additive placement assessment bank seed SQL")
    parser.add_argument("--manifest", type=Path, default=DEFAULT_MANIFEST)
    parser.add_argument("--output", type=Path, default=DEFAULT_OUTPUT)
    return parser.parse_args()


def main():
    args = parse_args()
    manifest = load_listening_items(args.manifest)
    bank = build_lessons(manifest["items"])
    owner_email = os.environ.get(OWNER_EMAIL_ENV) or None
    output_path = write_sql(bank, manifest["items"], args.output, owner_email=owner_email)
    print(f"Wrote {len(bank)} placement lessons / "
          f"{sum(len(lesson['questions']) for lesson in bank)} items to {output_path}")
    if owner_email:
        print(f"Pinned placement bank owner to {owner_email} ({OWNER_EMAIL_ENV}).")
    else:
        print("Owner resolves at apply time (existing teacher, first active teacher, then admin).")


if __name__ == "__main__":
    main()
