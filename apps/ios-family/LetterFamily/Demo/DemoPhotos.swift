#if DEBUG
    import FamilyCore
    import Foundation

    /// Debug builds only: the photos the demo family sent to a home's frame, drawn as simple
    /// sketches (the approved photos mockup's squares). Never written anywhere.
    @MainActor
    enum DemoPhotos {
        /// One made-up photo: who sent it, how many days ago, the words and the drawing.
        private struct Entry {
            let id: String
            let from: String
            let daysAgo: Int
            let note: String
            let sketch: Sketch
            var pixelWidth: CGFloat = 480
        }

        /// Twelve photos for Mom, newest first: Haruto's basketball photo (on her frame now) and
        /// eleven older ones from Haruto, Miho and Kenichi.
        static func mom(today: LocalDay, zone: TimeZone) -> [SentPhoto] {
            photos(momEntries, prefix: "mom", today: today, zone: zone)
        }

        /// Five photos for Dad.
        static func dad(today: LocalDay, zone: TimeZone) -> [SentPhoto] {
            photos([momEntries[2], momEntries[5], momEntries[11], momEntries[3], momEntries[8]], prefix: "dad", today: today, zone: zone)
        }

        private static func photos(_ entries: [Entry], prefix: String, today: LocalDay, zone: TimeZone) -> [SentPhoto] {
            entries.map { entry in
                SentPhoto(
                    id: "\(prefix)-\(entry.id)",
                    addedAtMillis: today.adding(days: -entry.daysAgo).millis(hour: 18, minute: 0, timeZone: zone),
                    jpeg: sketchJPEG(entry.sketch, pixelWidth: entry.pixelWidth),
                    note: entry.note,
                    from: entry.from
                )
            }
        }

        private static let momEntries: [Entry] = [
            Entry(id: "won", from: "Haruto", daysAgo: 2, note: "We won on Sunday!", sketch: DemoSketches.harutoPhoto, pixelWidth: 640),
            Entry(id: "cake", from: "Miho", daysAgo: 5, note: "Happy birthday, Mom!", sketch: cake),
            Entry(id: "hills", from: "Kenichi", daysAgo: 9, note: "The hills this morning", sketch: hills),
            Entry(id: "flower", from: "Haruto", daysAgo: 11, note: "From the school garden", sketch: flower),
            Entry(id: "cat", from: "Miho", daysAgo: 14, note: "Your cat's cousin", sketch: cat),
            Entry(id: "sunset", from: "Kenichi", daysAgo: 17, note: "Sunset by the sea", sketch: sunset),
            Entry(id: "kids", from: "Haruto", daysAgo: 20, note: "Me and Sora", sketch: kids),
            Entry(id: "persimmon", from: "Miho", daysAgo: 23, note: "The first persimmon", sketch: persimmon),
            Entry(id: "fuji", from: "Kenichi", daysAgo: 26, note: "Snow on the top already", sketch: snowyPeak),
            Entry(id: "tea", from: "Haruto", daysAgo: 29, note: "Tea time like you", sketch: tea),
            Entry(id: "leaves", from: "Miho", daysAgo: 32, note: "Leaves from the park", sketch: leaves),
            Entry(id: "boat", from: "Kenichi", daysAgo: 35, note: "Out on the bay", sketch: boat)
        ]

        private static let cake = Sketch(width: 60, height: 60, svg: """
            <rect width="60" height="60" fill="#F6E7D8">
            <rect x="14" y="30" width="32" height="18" rx="3" fill="#FAF7F5" stroke="#3E3C52" stroke-width="1">
            <path d="M14 36 h32" stroke="#E9A2B0" stroke-width="4">
            <path d="M22 30 v-6 M30 30 v-8 M38 30 v-6" stroke="#3E3C52" stroke-width="1.2">
            <circle cx="22" cy="22" r="1.6" fill="#F0B04A">
            <circle cx="30" cy="20" r="1.6" fill="#F0B04A">
            <circle cx="38" cy="22" r="1.6" fill="#F0B04A">
            """)

        private static let hills = Sketch(width: 60, height: 60, svg: """
            <rect width="60" height="60" fill="#DDEBD5">
            <path d="M0 44 L18 24 L30 36 L42 20 L60 40 V60 H0 Z" fill="#9BBF8E">
            <circle cx="46" cy="12" r="6" fill="#F3D27A">
            """)

        private static let flower = Sketch(width: 60, height: 60, svg: """
            <rect width="60" height="60" fill="#F3E9F6">
            <circle cx="30" cy="16" r="7" fill="#E9A2B0">
            <circle cx="44" cy="30" r="7" fill="#E9A2B0">
            <circle cx="30" cy="44" r="7" fill="#E9A2B0">
            <circle cx="16" cy="30" r="7" fill="#E9A2B0">
            <circle cx="30" cy="30" r="9" fill="#F0B04A">
            """)

        private static let cat = Sketch(width: 60, height: 60, svg: """
            <rect width="60" height="60" fill="#E7EEF7">
            <rect y="38" width="60" height="22" fill="#C9D9C3">
            <ellipse cx="30" cy="38" rx="14" ry="9" fill="#F2E3C9" stroke="#3E3C52" stroke-width="1">
            <circle cx="40" cy="30" r="6" fill="#F2E3C9" stroke="#3E3C52" stroke-width="1">
            <circle cx="42" cy="29" r="1" fill="#3E3C52">
            """)

        private static let sunset = Sketch(width: 60, height: 60, svg: """
            <rect width="60" height="60" fill="#FCEFD9">
            <rect y="44" width="60" height="16" fill="#9FC4D8">
            <circle cx="30" cy="40" r="12" fill="#F29B4B">
            """)

        private static let kids = Sketch(width: 60, height: 60, svg: """
            <rect width="60" height="60" fill="#CFE3F0">
            <rect y="40" width="60" height="20" fill="#E9D8B4">
            <circle cx="22" cy="30" r="6" fill="#FCE9DC">
            <circle cx="38" cy="30" r="6" fill="#FCE9DC">
            <path d="M16 60 C16 46 19 40 22 40 C25 40 28 46 28 60 Z M32 60 C32 46 35 40 38 40 C41 40 44 46 44 60 Z" fill="#B9C8E8">
            """)

        private static let persimmon = Sketch(width: 60, height: 60, svg: """
            <rect width="60" height="60" fill="#DDEBD5">
            <circle cx="30" cy="34" r="14" fill="#F0974A" stroke="#3E3C52" stroke-width="1">
            <path d="M23 21 L30 24 L37 21 L34 27 L26 27 Z" fill="#5E9A5A" stroke="#3E3C52" stroke-width="0.8">
            """)

        private static let snowyPeak = Sketch(width: 60, height: 60, svg: """
            <rect width="60" height="60" fill="#F6E7D8">
            <path d="M10 50 L30 18 L50 50 Z" fill="#C9D9C3" stroke="#3E3C52" stroke-width="1">
            <path d="M24 28 L30 18 L36 28 Z" fill="#FAF7F5">
            """)

        private static let tea = Sketch(width: 60, height: 60, svg: """
            <rect width="60" height="60" fill="#F3EDE4">
            <ellipse cx="29" cy="45" rx="16" ry="3" fill="#DDBE90">
            <rect x="18" y="28" width="22" height="16" rx="4" fill="#FAF7F5" stroke="#3E3C52" stroke-width="1">
            <path d="M40 32 C46 32 46 40 40 40" stroke="#3E3C52" stroke-width="1.2">
            <path d="M24 22 C22 18 26 16 24 12 M32 22 C30 18 34 16 32 12" stroke="#A3A3AE" stroke-width="1.2">
            """)

        private static let leaves = Sketch(width: 60, height: 60, svg: """
            <rect width="60" height="60" fill="#FCEFD9">
            <path d="M14 40 C14 26 26 18 38 18 C38 32 28 42 14 40 Z" fill="#E9883E" stroke="#3E3C52" stroke-width="1">
            <path d="M14 40 L30 26" stroke="#3E3C52" stroke-width="1">
            <path d="M30 48 C30 38 38 32 48 32 C48 42 40 48 30 48 Z" fill="#F3D27A" stroke="#3E3C52" stroke-width="1">
            """)

        private static let boat = Sketch(width: 60, height: 60, svg: """
            <rect width="60" height="60" fill="#E7EEF7">
            <rect y="40" width="60" height="20" fill="#9FC4D8">
            <path d="M30 38 V16 L43 34 Z" fill="#FAF7F5" stroke="#3E3C52" stroke-width="1">
            <path d="M16 38 L44 38 L40 45 L20 45 Z" fill="#DDBE90" stroke="#3E3C52" stroke-width="1">
            """)
    }
#endif
