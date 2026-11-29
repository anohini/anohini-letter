import Testing
@testable import FamilyCore

@Suite("Call a home")
struct HomeCallTests {
    @Test("a number is kept per home on this phone; blank forgets it")
    func store() {
        let storage = MemoryStorage()
        let store = KeyValuePhoneNumberStore(storage: storage)
        #expect(store.load(householdId: "h1") == nil)
        store.save(householdId: "h1", number: " 0268-00-0000 ")
        store.save(householdId: "h2", number: "+81 90 1234 5678")
        #expect(KeyValuePhoneNumberStore(storage: storage).load(householdId: "h1") == "0268-00-0000")
        #expect(store.load(householdId: "h2") == "+81 90 1234 5678")
        store.save(householdId: "h1", number: "  ")
        #expect(store.load(householdId: "h1") == nil)
        store.save(householdId: "h2", number: nil)
        #expect(store.load(householdId: "h2") == nil)
        #expect(storage.values.get().isEmpty)
    }

    @Test("the number field keeps what a phone number is made of, at most 24 characters")
    func input() {
        #expect(phoneNumberInput("0268-00-0000") == "0268-00-0000")
        #expect(phoneNumberInput("+81 (90) 1234-5678") == "+81 (90) 1234-5678")
        #expect(phoneNumberInput("tel:0268\n00") == "026800")
        #expect(phoneNumberInput(String(repeating: "1", count: 30)).count == phoneNumberMaxChars)
    }

    @Test("Call: with a number the phone's call prompt, without one the settings with the number field")
    func resolution() {
        #expect(callAction(storedNumber: "0268-00-0000") == .dial("tel:0268000000"))
        #expect(callAction(storedNumber: "+81 90-1234-5678") == .dial("tel:+819012345678"))
        #expect(callAction(storedNumber: nil) == .askForNumber)
        #expect(callAction(storedNumber: "---") == .askForNumber)
    }

    @Test("a number as a tel URL: its digits, with a leading +")
    func telURL() {
        #expect(telURLString("+81 90-1234-5678") == "tel:+819012345678")
        #expect(telURLString("(03) 1234 5678") == "tel:0312345678")
        #expect(telURLString("call me") == nil)
    }

    @Test("the words around Call")
    func words() {
        #expect(callLabel("Mom") == "Call Mom")
        #expect(phoneFieldLabel("Mom") == "Mom's number for Call")
        #expect(phoneKeptText == "Kept on this phone only.")
    }
}

@Suite("Home names")
struct HomeNameTests {
    @Test("quick names for who lives there")
    func quickNames() {
        #expect(quickHomeNames == ["Mom", "Dad", "Grandma", "Grandpa"])
        #expect(quickHomeNames.allSatisfy { homeLabelInput($0) == $0 })
    }

    @Test("possessives and the pair button")
    func labels() {
        #expect(possessive("Mom") == "Mom's")
        #expect(possessive("Grandparents") == "Grandparents'")
        #expect(pairButtonLabel("Mom") == "Pair with Mom's home")
        #expect(pairButtonLabel("  ") == "Pair with this home")
        #expect(pairButtonLabel(" Dad ") == "Pair with Dad's home")
        #expect(homeSettingsLabel("Mom") == "Mom's settings")
    }

    @Test("the character screen names the person")
    func character() {
        #expect(characterInviteText("Mom") == "Ano can draw Mom\ninto each letter.")
        #expect(characterConsentText("Mom") == "Mom said yes to a picture character made from one photo.")
        #expect(choosePhotoOfLabel("Mom") == "Choose a photo of Mom")
        #expect(characterRowNote("Mom") == "Made once from one photo, with Mom's OK")
    }
}
