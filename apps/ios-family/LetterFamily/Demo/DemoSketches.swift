#if DEBUG
    import SwiftUI

    /// Debug builds only: the made-up pictures of the demo, drawn from the approved mockups
    /// (stand-ins for Ano's real pictures and a family photo). Never written anywhere.
    enum DemoSketches {
        /// Mom watering the plants by the window.
        static let momWatering = Sketch(width: 300, height: 180, svg: """
            <rect width="300" height="180" fill="#FFFDF8">
            <rect x="170" y="18" width="104" height="84" fill="#E6F0F5" stroke="#3E3C52" stroke-width="1.5">
            <line x1="222" y1="18" x2="222" y2="102" stroke="#3E3C52" stroke-width="1.5">
            <line x1="170" y1="60" x2="274" y2="60" stroke="#3E3C52" stroke-width="1.5">
            <path d="M12 152 H288" stroke="#3E3C52" stroke-width="1.2" stroke-linecap="round">
            <path d="M206 152 L211 124 H241 L246 152 Z" fill="#EDA985" stroke="#3E3C52" stroke-width="1.5">
            <path d="M226 124 C220 106 206 100 200 92 M226 124 C228 104 240 96 250 90 M226 124 C226 108 228 98 227 86" stroke="#5E9A5A" stroke-width="2" fill="none" stroke-linecap="round">
            <ellipse cx="200" cy="92" rx="8" ry="4" fill="#9BCB93">
            <ellipse cx="250" cy="90" rx="8" ry="4" fill="#9BCB93">
            <ellipse cx="227" cy="85" rx="5" ry="7" fill="#9BCB93">
            <path d="M96 152 C96 118 110 102 126 102 C142 102 156 118 156 152 Z" fill="#B9C8E8" stroke="#3E3C52" stroke-width="1.5">
            <circle cx="126" cy="80" r="22" fill="#FCE9DC" stroke="#3E3C52" stroke-width="1.5">
            <path d="M104 78 C105 58 147 58 148 78 C140 68 112 68 104 78 Z" fill="#A3A3AE" stroke="#3E3C52" stroke-width="1.5">
            <circle cx="126" cy="56" r="7" fill="#A3A3AE" stroke="#3E3C52" stroke-width="1.5">
            <circle cx="118" cy="82" r="1.9" fill="#3E3C52">
            <circle cx="134" cy="82" r="1.9" fill="#3E3C52">
            <ellipse cx="112" cy="89" rx="4" ry="2.5" fill="#F4A6A6">
            <ellipse cx="140" cy="89" rx="4" ry="2.5" fill="#F4A6A6">
            <path d="M121 93 Q126 97 131 93" stroke="#3E3C52" stroke-width="1.3" fill="none" stroke-linecap="round">
            <path d="M142 114 C150 118 154 121 160 123" stroke="#3E3C52" stroke-width="1.5" fill="none" stroke-linecap="round">
            <rect x="158" y="118" width="22" height="16" rx="3" fill="#A8CBE0" stroke="#3E3C52" stroke-width="1.5">
            <path d="M180 122 L197 111" stroke="#3E3C52" stroke-width="2" stroke-linecap="round">
            <path d="M199 114 l2 5 M203 112 l2 5 M201 119 l2 5" stroke="#7FB6D6" stroke-width="1.5" stroke-linecap="round">
            <path d="M40 152 C40 140 48 134 56 138 C62 130 72 134 70 144 C74 146 74 152 70 152 Z" fill="#F2E3C9" stroke="#3E3C52" stroke-width="1.3">
            <circle cx="51" cy="141" r="1.2" fill="#3E3C52">
            <circle cx="58" cy="141" r="1.2" fill="#3E3C52">
            """)

        /// Dad reading the newspaper at the low table.
        static let dadReading = Sketch(width: 300, height: 180, svg: """
            <rect width="300" height="180" fill="#FFFDF8">
            <path d="M12 152 H288" stroke="#3E3C52" stroke-width="1.2" stroke-linecap="round">
            <path d="M122 120 C122 96 134 86 150 86 C166 86 178 96 178 120 Z" fill="#C9D9C3" stroke="#3E3C52" stroke-width="1.5">
            <circle cx="150" cy="64" r="21" fill="#FCE9DC" stroke="#3E3C52" stroke-width="1.5">
            <path d="M130 58 C134 44 166 44 170 58 C160 52 140 52 130 58 Z" fill="#7C7C88" stroke="#3E3C52" stroke-width="1.5">
            <circle cx="142" cy="66" r="5" fill="none" stroke="#3E3C52" stroke-width="1.3">
            <circle cx="158" cy="66" r="5" fill="none" stroke="#3E3C52" stroke-width="1.3">
            <path d="M147 66 h6" stroke="#3E3C52" stroke-width="1.3">
            <circle cx="142" cy="66" r="1.5" fill="#3E3C52">
            <circle cx="158" cy="66" r="1.5" fill="#3E3C52">
            <ellipse cx="137" cy="74" rx="3.5" ry="2.2" fill="#F4A6A6">
            <ellipse cx="163" cy="74" rx="3.5" ry="2.2" fill="#F4A6A6">
            <path d="M106 96 L150 90 L194 96 L194 122 L150 116 L106 122 Z" fill="#F4F2EB" stroke="#3E3C52" stroke-width="1.5" stroke-linejoin="round">
            <path d="M150 90 V116 M114 102 H142 M114 108 H142 M158 102 H186 M158 108 H186" stroke="#9C9DA6" stroke-width="1.2">
            <rect x="64" y="122" width="172" height="10" rx="2" fill="#DDBE90" stroke="#3E3C52" stroke-width="1.5">
            <path d="M76 132 V152 M224 132 V152" stroke="#3E3C52" stroke-width="2" stroke-linecap="round">
            <circle cx="210" cy="114" r="7" fill="#F0974A" stroke="#3E3C52" stroke-width="1.3">
            <circle cx="224" cy="115" r="6.5" fill="#F0974A" stroke="#3E3C52" stroke-width="1.3">
            <path d="M208 107 l4 -3 M222 108 l3 -3" stroke="#5E9A5A" stroke-width="2" stroke-linecap="round">
            """)

        /// Mom's picture character.
        static let momCharacter = Sketch(width: 56, height: 56, svg: """
            <rect width="56" height="56" fill="#FFFDF8">
            <path d="M10 56 C10 42 18 36 28 36 C38 36 46 42 46 56 Z" fill="#B9C8E8" stroke="#3E3C52" stroke-width="1.3">
            <circle cx="28" cy="24" r="12" fill="#FCE9DC" stroke="#3E3C52" stroke-width="1.3">
            <path d="M16 23 C17 12 39 12 40 23 C35 17 21 17 16 23 Z" fill="#A3A3AE" stroke="#3E3C52" stroke-width="1.3">
            <circle cx="24" cy="25" r="1.2" fill="#3E3C52">
            <circle cx="32" cy="25" r="1.2" fill="#3E3C52">
            """)

        /// Ken's picture character (board 5).
        static let kenCharacter = Sketch(width: 56, height: 56, svg: """
            <rect width="56" height="56" fill="#FFFDF8">
            <path d="M10 56 C10 42 18 36 28 36 C38 36 46 42 46 56 Z" fill="#E8C9A0" stroke="#3E3C52" stroke-width="1.1">
            <circle cx="28" cy="24" r="12" fill="#FCE9DC" stroke="#3E3C52" stroke-width="1.1">
            <path d="M16 23 C17 12 39 12 40 23 C35 17 21 17 16 23 Z" fill="#4A4A5A" stroke="#3E3C52" stroke-width="1.1">
            <circle cx="24" cy="25" r="1.1" fill="#3E3C52">
            <circle cx="32" cy="25" r="1.1" fill="#3E3C52">
            <ellipse cx="21" cy="29" rx="2.2" ry="1.4" fill="#F4A6A6">
            <ellipse cx="35" cy="29" rx="2.2" ry="1.4" fill="#F4A6A6">
            <path d="M25.5 31 Q28 33 30.5 31" fill="none" stroke="#3E3C52" stroke-width="1">
            """)

        /// A stand-in for a person's face photo (the F1 board's figure): `shirt` and `hair`
        /// colours on a warm backdrop.
        static func facePhoto(shirt: String, hair: String) -> Sketch {
            Sketch(width: 100, height: 120, svg: """
                <rect width="100" height="120" fill="#D8CFC8">
                <path d="M10 120 C12 92 30 82 50 82 C70 82 88 92 90 120 Z" fill="\(shirt)">
                <ellipse cx="50" cy="54" rx="19" ry="23" fill="#E9CDB8">
                <path d="M31 50 C32 26 68 26 69 50 C62 38 38 38 31 50 Z" fill="\(hair)">
                """)
        }

        /// The photo Haruto sends: him with the basketball.
        static let harutoPhoto = Sketch(width: 296, height: 222, svg: """
            <rect width="296" height="222" fill="#CFE3F0">
            <rect y="150" width="296" height="72" fill="#E9D8B4">
            <path d="M120 222 C120 170 134 150 150 150 C166 150 180 170 180 222 Z" fill="#3E6FB0">
            <circle cx="150" cy="122" r="26" fill="#FCE9DC">
            <path d="M124 116 C126 94 174 94 176 116 C166 104 134 104 124 116 Z" fill="#3E3C52">
            <path d="M140 132 Q150 140 160 132" stroke="#3E3C52" stroke-width="2.5" fill="none" stroke-linecap="round">
            <circle cx="141" cy="120" r="2.5" fill="#3E3C52">
            <circle cx="159" cy="120" r="2.5" fill="#3E3C52">
            <circle cx="214" cy="150" r="30" fill="#E9883E" stroke="#3E3C52" stroke-width="2">
            <path d="M184 150 H244 M214 120 V180 M193 129 C205 141 205 159 193 171 M235 129 C223 141 223 159 235 171" stroke="#3E3C52" stroke-width="1.6" fill="none">
            """)
    }
#endif
