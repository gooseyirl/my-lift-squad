import SwiftUI
import SwiftData

@main
struct MyLiftSquadApp: App {
    let modelContainer: ModelContainer
    @AppStorage("theme_preference") private var themePreference: String = "system"

    init() {
        do {
            if Demo.scene != nil {
                // Demo scenes use a throwaway in-memory store, never the real squads.
                modelContainer = try ModelContainer(
                    for: Squad.self, Athlete.self, CompetitionEntry.self,
                    configurations: ModelConfiguration(isStoredInMemoryOnly: true)
                )
                Demo.seed(modelContainer.mainContext)
            } else {
                modelContainer = try ModelContainer(
                    for: Squad.self, Athlete.self, CompetitionEntry.self
                )
            }
        } catch {
            fatalError("Failed to create ModelContainer: \(error)")
        }
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
                .modelContainer(modelContainer)
                .preferredColorScheme(Demo.scene == nil ? colorScheme(for: themePreference) : (Demo.scene == "dark" ? .dark : .light))
        }
    }

    private func colorScheme(for preference: String) -> ColorScheme? {
        switch preference {
        case "light": return .light
        case "dark": return .dark
        default: return nil
        }
    }
}

/// Debug builds only: launch with `-MLSDemo <scene>` to open on a screen with
/// made-up example lifters (an in-memory store), for the App Store screenshot
/// workflows (scenes in .github/app.env): squads, squad, settings, dark.
/// Release builds always see nil. The names are invented, not real athletes.
enum Demo {
    static let scene: String? = {
        #if DEBUG
        // `-MLSDemo <scene>` on launch, or the MLSDemo default (set by the
        // review demo hook, since that launch is a tap on the Home Screen icon).
        if let scene = UserDefaults.standard.string(forKey: "MLSDemo") { return scene }
        #endif
        return nil
    }()

    static let mainSquad = "Club Squad"

    @MainActor static func seed(_ context: ModelContext) {
        let squads = ["Club Squad", "Nationals 2027", "Training Partners"].map { Squad(name: $0) }
        squads.forEach { context.insert($0) }
        // squad index, name, gender, class, squat, bench, deadlift, DOTS
        let lifters: [(Int, String, String, String, Double, Double, Double, Double)] = [
            (0, "Aoife Brennan", "F", "63", 155, 92.5, 182.5, 470),
            (0, "Ciarán Doyle", "M", "93", 260, 170, 300, 460),
            (0, "Niamh Kelly", "F", "69", 170, 97.5, 200, 490),
            (0, "Seán Murphy", "M", "83", 235, 160, 285, 458),
            (0, "Orla Walsh", "F", "57", 140, 82.5, 172.5, 455),
            (0, "Darragh Byrne", "M", "105", 280, 185, 310, 465),
            (1, "Róisín Quinn", "F", "76", 182.5, 105, 215, 505),
            (1, "Cian O'Neill", "M", "74", 220, 147.5, 262.5, 455),
            (2, "Eimear Ryan", "F", "52", 125, 72.5, 160, 445),
        ]
        for (i, l) in lifters.enumerated() {
            let a = Athlete(
                name: l.1, slug: "demo\(i + 1)", country: "Ireland", federation: "IDFPA",
                bestSquatKg: l.4, bestBenchKg: l.5, bestDeadliftKg: l.6, bestTotalKg: l.4 + l.5 + l.6,
                bestGlPoints: l.7 / 5, bestDots: l.7, dataSource: "opl",
                weightClass: l.3, equipment: "Raw", lastCompDate: "2026-11-\(10 + i)",
                gender: l.2, isFavourite: i == 1 || i == 2
            )
            context.insert(a)
            a.squad = squads[l.0]
        }
        try? context.save()
    }
}
