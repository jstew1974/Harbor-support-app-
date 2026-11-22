package com.example.data

import com.example.model.BuiltInCopingStrategy
import com.example.model.StructuredJournalPrompt

object BuiltInCopingResources {

    val strategies = listOf(
        BuiltInCopingStrategy(
            id = "box_breathing",
            title = "Box Breathing (4-4-4-4)",
            category = "Nervous System Reset",
            durationLabel = "2–4 min",
            summary = "Slows heart rate and calms acute anxiety or panic through steady rhythm.",
            steps = listOf(
                "Sit comfortably with your shoulders relaxed.",
                "Inhale slowly through your nose for 4 seconds.",
                "Hold your breath gently for 4 seconds.",
                "Exhale evenly through your mouth for 4 seconds.",
                "Rest at the bottom of the breath for 4 seconds and repeat 4–6 cycles."
            )
        ),
        BuiltInCopingStrategy(
            id = "grounding_54321",
            title = "5-4-3-2-1 Sensory Grounding",
            category = "Grounding",
            durationLabel = "3 min",
            summary = "Anchors your attention back into the physical present during overwhelm or dissociation.",
            steps = listOf(
                "Name 5 things you can see around you right now.",
                "Notice 4 things you can physically feel (chair, fabric, feet on floor).",
                "Listen for 3 distinct sounds in your environment.",
                "Identify 2 things you can smell (or take 2 slow breaths).",
                "Notice 1 thing you can taste, or name 1 kind thing for yourself."
            )
        ),
        BuiltInCopingStrategy(
            id = "cognitive_reframe",
            title = "Compassionate Thought Check",
            category = "Cognitive Reframing",
            durationLabel = "5 min",
            summary = "Separates painful automatic thoughts from objective facts.",
            steps = listOf(
                "Write down the distressing thought exactly as it appears.",
                "Ask: What evidence supports this thought, and what evidence does not?",
                "Ask: If a close friend felt this way, what gentle words would I say to them?",
                "Formulate a balanced, realistic alternative thought."
            )
        ),
        BuiltInCopingStrategy(
            id = "pmr",
            title = "Progressive Muscle Release",
            category = "Somatic Calm",
            durationLabel = "6 min",
            summary = "Releases stored physical tension from head to toe.",
            steps = listOf(
                "Curl your toes and tense your feet for 5 seconds, then release for 10 seconds.",
                "Gently tense your shoulders up toward your ears for 5 seconds, then drop them.",
                "Clench your hands into soft fists for 5 seconds, then open and shake them out.",
                "Unclench your jaw and soften the space between your eyebrows."
            )
        ),
        BuiltInCopingStrategy(
            id = "tipp_cool",
            title = "TIPP Temperature Reset",
            category = "Distress Tolerance",
            durationLabel = "2 min",
            summary = "Activates the mammalian dive reflex to rapidly lower emotional intensity.",
            steps = listOf(
                "Splash cool water on your face or hold a cool compress against your cheeks for 30 seconds.",
                "Take slow paced breaths where your exhale is longer than your inhale (4s in, 6s out).",
                "Allow your body a minute to settle before making any decisions."
            )
        )
    )

    val structuredJournalPrompts = listOf(
        StructuredJournalPrompt(
            category = "Actionable Next Step",
            promptText = "What weighed on your mind today, and what is one small thing within your control right now?",
            gentleStarter = "One small, manageable step I can focus on right now is...",
            recommendedCopingTag = "Cognitive Reframing"
        ),
        StructuredJournalPrompt(
            category = "Emotional Awareness",
            promptText = "Which emotion showed up most strongly today, and what need might it be trying to highlight?",
            gentleStarter = "Right now, the feeling taking up the most space in me is...",
            recommendedCopingTag = "Grounding"
        ),
        StructuredJournalPrompt(
            category = "Gratitude & Wins",
            promptText = "What are two or three tiny moments of comfort, relief, or quiet progress from the past 24 hours?",
            gentleStarter = "A quiet moment of relief I noticed recently was...",
            recommendedCopingTag = "Somatic Calm"
        ),
        StructuredJournalPrompt(
            category = "Self-Compassion",
            promptText = "If a close friend were carrying what you carried today, what gentle words would you offer them?",
            gentleStarter = "If I spoke to myself with the kindness I give a friend, I would say...",
            recommendedCopingTag = "Cognitive Reframing"
        ),
        StructuredJournalPrompt(
            category = "Grounding & Calm",
            promptText = "Where in your body are you holding tension right now, and what could help you soften even 10%?",
            gentleStarter = "Right now, my body feels...",
            recommendedCopingTag = "Nervous System Reset"
        )
    )

    val journalPrompts = structuredJournalPrompts.map { it.promptText }
}
