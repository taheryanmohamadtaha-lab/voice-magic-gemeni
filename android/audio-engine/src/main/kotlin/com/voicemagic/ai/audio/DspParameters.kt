package com.voicemagic.ai.audio

enum class EffectCategory {
    HUMAN,
    SCIFI_MONSTER,
    FUN_CARTOON,
    STUDIO_SPACE,
    CUSTOM
}

data class DspParameters(
    val pitchSemitones: Float = 0f,
    val formantShift: Float = 0f,
    val intensity: Float = 1f,
    val echoMix: Float = 0f,
    val echoDelayMs: Float = 220f,
    val reverbMix: Float = 0f,
    val ringModHz: Float = 0f,
    val distortion: Float = 0f,
    val eqLowDb: Float = 0f,
    val eqMidDb: Float = 0f,
    val eqHighDb: Float = 0f,
    val noiseGateThreshold: Float = 0f,
    val bandPassRadio: Boolean = false,
    val muted: Boolean = false,
    val outputGain: Float = 1f
)

data class VoiceEffectPreset(
    val id: String,
    val nameEn: String,
    val nameFa: String,
    val descEn: String,
    val descFa: String,
    val category: EffectCategory,
    val isOnlineAi: Boolean = false,
    val isPremium: Boolean = false,
    val params: DspParameters
)

object VoiceEffectsCatalog {
    val builtInEffects: List<VoiceEffectPreset> = listOf(
        VoiceEffectPreset(
            id = "natural",
            nameEn = "Natural Studio",
            nameFa = "طبیعی استودیویی",
            descEn = "Clean microphone with subtle studio warmth and noise gate.",
            descFa = "صدای طبیعی با حذف نویز ملایم و شفافیت استودیویی.",
            category = EffectCategory.STUDIO_SPACE,
            params = DspParameters(eqHighDb = 1.5f, noiseGateThreshold = 0.01f)
        ),
        VoiceEffectPreset(
            id = "male",
            nameEn = "Male Voice",
            nameFa = "صدای مردانه",
            descEn = "Deeper pitch and warmer low-end formant character.",
            descFa = "کاهش زیر و بمی و تقویت فرکانس‌های بم برای صدای مردانه.",
            category = EffectCategory.HUMAN,
            params = DspParameters(pitchSemitones = -4.2f, formantShift = -0.35f, eqLowDb = 3f)
        ),
        VoiceEffectPreset(
            id = "female",
            nameEn = "Female Voice",
            nameFa = "صدای زنانه",
            descEn = "Higher pitch and brighter upper-mid vocal clarity.",
            descFa = "افزایش زیر و بمی و شفافیت فرکانس‌های میانی-بالا.",
            category = EffectCategory.HUMAN,
            params = DspParameters(pitchSemitones = 4.5f, formantShift = 0.35f, eqHighDb = 3f)
        ),
        VoiceEffectPreset(
            id = "child",
            nameEn = "Child Voice",
            nameFa = "صدای کودک",
            descEn = "Bright, playful higher pitch with light formant lift.",
            descFa = "صدای شاد و زیر شبیه کودک با فرمَنت بالا.",
            category = EffectCategory.HUMAN,
            params = DspParameters(pitchSemitones = 6.5f, formantShift = 0.55f, eqHighDb = 4f)
        ),
        VoiceEffectPreset(
            id = "elderly",
            nameEn = "Elderly Voice",
            nameFa = "صدای سالمند",
            descEn = "Warm mid-focused tone with subtle vocal texture.",
            descFa = "صدای پخته و گرم با تمرکز بر فرکانس‌های میانی.",
            category = EffectCategory.HUMAN,
            params = DspParameters(pitchSemitones = -2.0f, formantShift = -0.2f, eqMidDb = 3.5f, eqHighDb = -3f, ringModHz = 14f, intensity = 0.7f)
        ),
        VoiceEffectPreset(
            id = "robot",
            nameEn = "Robot",
            nameFa = "ربات",
            descEn = "Metallic ring-modulated cybernetic voice.",
            descFa = "صدای فلزی و ماشینی با مدولاسیون حلقوی.",
            category = EffectCategory.SCIFI_MONSTER,
            params = DspParameters(ringModHz = 65f, eqMidDb = 4f, reverbMix = 0.15f)
        ),
        VoiceEffectPreset(
            id = "alien",
            nameEn = "Alien",
            nameFa = "فضایی",
            descEn = "Otherworldly modulated tone with deep space echo.",
            descFa = "صدای فرازمینی با مدولاسیون فرکانس و اکوی فضایی.",
            category = EffectCategory.SCIFI_MONSTER,
            params = DspParameters(pitchSemitones = 2.5f, ringModHz = 135f, echoMix = 0.35f, echoDelayMs = 160f, reverbMix = 0.4f)
        ),
        VoiceEffectPreset(
            id = "monster",
            nameEn = "Monster",
            nameFa = "هیولا",
            descEn = "Growling sub-bass pitch with saturated grit and cavern reverb.",
            descFa = "صدای خشن و بسیار بم با اعوجاج و پژواک غار.",
            category = EffectCategory.SCIFI_MONSTER,
            params = DspParameters(pitchSemitones = -7.5f, formantShift = -0.6f, distortion = 0.45f, eqLowDb = 6f, reverbMix = 0.35f)
        ),
        VoiceEffectPreset(
            id = "cartoon",
            nameEn = "Cartoon",
            nameFa = "کارتونی",
            descEn = "Lively animated pitch shift with crisp presence.",
            descFa = "صدای پرانرژی و کارتونی با وضوح بالا.",
            category = EffectCategory.FUN_CARTOON,
            params = DspParameters(pitchSemitones = 5.5f, formantShift = 0.45f, eqMidDb = 3f)
        ),
        VoiceEffectPreset(
            id = "helium",
            nameEn = "Helium",
            nameFa = "گاز هلیوم",
            descEn = "Classic high-pitched helium balloon voice.",
            descFa = "صدای کلاسیک و بامزه شبیه تنفس گاز هلیوم.",
            category = EffectCategory.FUN_CARTOON,
            params = DspParameters(pitchSemitones = 9.0f, formantShift = 0.7f, eqHighDb = 4f)
        ),
        VoiceEffectPreset(
            id = "chipmunk",
            nameEn = "Chipmunk",
            nameFa = "سنجابی",
            descEn = "Ultra-bright squeaky chipmunk character voice.",
            descFa = "صدای بسیار زیر و سریع شبیه سنجاب کارتونی.",
            category = EffectCategory.FUN_CARTOON,
            params = DspParameters(pitchSemitones = 11.0f, formantShift = 0.85f, eqHighDb = 5f)
        ),
        VoiceEffectPreset(
            id = "deep",
            nameEn = "Deep Voice",
            nameFa = "صدای بم عمیق",
            descEn = "Rich bass announcer tone with controlled low-end.",
            descFa = "صدای بم و پرطنین مناسب گویندگی و تیزر.",
            category = EffectCategory.HUMAN,
            params = DspParameters(pitchSemitones = -5.5f, formantShift = -0.4f, eqLowDb = 5f, eqHighDb = 1.5f)
        ),
        VoiceEffectPreset(
            id = "radio",
            nameEn = "Radio Voice",
            nameFa = "صدای رادیویی",
            descEn = "Vintage broadcast bandpass with punchy mid compression.",
            descFa = "صدای کلاسیک رادیویی با فیلتر باندگذر و گرمای آنالوگ.",
            category = EffectCategory.STUDIO_SPACE,
            params = DspParameters(bandPassRadio = true, eqMidDb = 4f, distortion = 0.15f)
        ),
        VoiceEffectPreset(
            id = "telephone",
            nameEn = "Telephone",
            nameFa = "تلفنی",
            descEn = "Narrow-band 300Hz–3.4kHz telephone line simulation.",
            descFa = "شبیه‌سازی صدای خط تلفن قدیمی.",
            category = EffectCategory.STUDIO_SPACE,
            params = DspParameters(bandPassRadio = true, eqLowDb = -6f, eqHighDb = -5f, distortion = 0.2f)
        ),
        VoiceEffectPreset(
            id = "echo",
            nameEn = "Echo Hall",
            nameFa = "اکوی سالن",
            descEn = "Rhythmic stereo-style delay reflections.",
            descFa = "تکرار ریتمیک صدا با تاخیر قابل تنظیم.",
            category = EffectCategory.STUDIO_SPACE,
            params = DspParameters(echoMix = 0.55f, echoDelayMs = 280f)
        ),
        VoiceEffectPreset(
            id = "reverb",
            nameEn = "Cathedral Reverb",
            nameFa = "ریورب تالار",
            descEn = "Lush ambient acoustic space.",
            descFa = "پژواک عمیق و طبیعی در فضای بزرگ.",
            category = EffectCategory.STUDIO_SPACE,
            params = DspParameters(reverbMix = 0.6f, eqHighDb = 2f)
        ),
        VoiceEffectPreset(
            id = "cinematic",
            nameEn = "Cinematic Trailer",
            nameFa = "سینمایی حماسی",
            descEn = "Epic trailer voice with sub-bass weight and dramatic hall reverb.",
            descFa = "صدای حماسی تریلر فیلم با باس قوی و پژواک سینمایی.",
            category = EffectCategory.STUDIO_SPACE,
            isPremium = true,
            params = DspParameters(pitchSemitones = -3.5f, formantShift = -0.3f, eqLowDb = 6f, eqHighDb = 2f, reverbMix = 0.45f, distortion = 0.1f)
        ),
        VoiceEffectPreset(
            id = "ai_studio_neural",
            nameEn = "Neural Studio Clone",
            nameFa = "تبدیل عصبی ابری (AI)",
            descEn = "Cloud neural voice conversion (requires configured backend AI provider).",
            descFa = "تبدیل صدای هوشمند ابری (نیازمند اتصال به سرور هوش مصنوعی).",
            category = EffectCategory.CUSTOM,
            isOnlineAi = true,
            isPremium = true,
            params = DspParameters()
        )
    )
}
