package com.anohini.letter.family.ui

/*
 * The drawings the screens show themselves (the approved mockups' markup, as on iOS).
 */

/** The envelope with its gold seal: before today's letter. */
val ENVELOPE_SKETCH = Sketch(
    86f, 62f,
    """
    <rect x="3" y="8" width="80" height="51" rx="4" fill="#FAF7F5" stroke="#3E3C52" stroke-width="1.8">
    <path d="M5 11 L43 38 L81 11" fill="none" stroke="#3E3C52" stroke-width="1.8">
    <circle cx="68" cy="14" r="9" fill="#D2A64C" stroke="#3E3C52" stroke-width="1.5">
    """
)

/**
 * The character screen's example of Ano's picture: the person by the window with a cup of
 * tea, in the picture-diary style. Only an example; it is never sent anywhere.
 */
val TEA_BY_THE_WINDOW_SKETCH = Sketch(
    300f, 180f,
    """
    <rect width="300" height="180" fill="#FFFDF8">
    <rect x="170" y="18" width="104" height="84" fill="#E6F0F5" stroke="#3E3C52" stroke-width="1.5">
    <line x1="222" y1="18" x2="222" y2="102" stroke="#3E3C52" stroke-width="1.5">
    <line x1="170" y1="60" x2="274" y2="60" stroke="#3E3C52" stroke-width="1.5">
    <path d="M12 152 H288" stroke="#3E3C52" stroke-width="1.2">
    <path d="M96 152 C96 118 110 102 126 102 C142 102 156 118 156 152 Z" fill="#B9C8E8" stroke="#3E3C52" stroke-width="1.5">
    <circle cx="126" cy="80" r="22" fill="#FCE9DC" stroke="#3E3C52" stroke-width="1.5">
    <path d="M104 78 C105 58 147 58 148 78 C140 68 112 68 104 78 Z" fill="#A3A3AE" stroke="#3E3C52" stroke-width="1.5">
    <circle cx="126" cy="56" r="7" fill="#A3A3AE" stroke="#3E3C52" stroke-width="1.5">
    <circle cx="118" cy="82" r="1.9" fill="#3E3C52">
    <circle cx="134" cy="82" r="1.9" fill="#3E3C52">
    <ellipse cx="112" cy="89" rx="4" ry="2.5" fill="#F4A6A6">
    <ellipse cx="140" cy="89" rx="4" ry="2.5" fill="#F4A6A6">
    <path d="M121 93 Q126 97 131 93" stroke="#3E3C52" stroke-width="1.3" fill="none">
    <rect x="196" y="126" width="34" height="26" rx="4" fill="#F7E3B5" stroke="#3E3C52" stroke-width="1.5">
    <path d="M230 132 c8 0 8 12 0 12" fill="none" stroke="#3E3C52" stroke-width="1.5">
    <path d="M206 120 c-3 -6 3 -8 0 -14 M218 120 c-3 -6 3 -8 0 -14" fill="none" stroke="#9C9DA6" stroke-width="1.2">
    """
)
