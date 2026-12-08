import SwiftUI
import VectoraSample

/// Semantic product search with the SKaiNET engine, plus an on-device check of the embeddings
/// against the Python sentence-transformers reference vectors.
struct ContentView: View {
    @State private var query = "hi. give me a list of your best nike shoes that are in black color"
    @State private var results: [SearchHit] = []
    @State private var status = "Loading model…"
    @State private var checkLines: [String] = []
    @State private var session: EmbeddingSession?

    let products = [
        "Nike Air Max 270 - Black",
        "Nike Air Force 1 '07 - Black",
        "Nike Zoom Pegasus 40 - Black/Anthracite",
        "Nike Revolution 6 Next Nature - Triple Black",
        "Nike Court Vision Low - Black/Black",
        "Nike Blazer Mid '77 Vintage - Black/White",
        "Nike Air Max Excee - Black/White",
        "Nike Tanjun - Black/White",
        "Nike Downshifter 12 - Black/Dark Smoke Grey",
        "Nike Air Max Dawn - Black/White",
        "Nike Air Max 90 - Black/Black/White",
        "Nike Air Max 97 - Black/White",
        "Nike Air Max Plus - Black/Black",
        "Nike Waffle Debut - Black/White",
        "Nike React Vision - Black/White/Grey",
        "Nike SB Dunk Low Pro - Black/White",
        "Nike Air Huarache - Triple Black",
        "Nike Air Presto - Black/Black",
        "Nike Air VaporMax Plus - Triple Black",
        "Nike Renew Ride 3 - Black/White",
        "Nike Quest 5 - Black/White",
        "Nike Legend Essential 3 Next Nature - Black",
        "Nike SuperRep Go 3 Next Nature Flyknit - Black",
        "Nike MC Trainer 2 - Black/White",
        "Nike Juniper Trail 2 Next Nature - Black",
        "Adidas Ultraboost 22 - Core Black",
        "Puma Suede Classic XXI - Puma Black",
        "Reebok Classic Leather - Black",
        "New Balance 574 - Black/White",
        "Asics Gel-Kayano 29 - Black/White"
    ]

    var body: some View {
        VStack(alignment: .leading) {
            Text("Vectora Search")
                .font(.largeTitle)
                .bold()

            Text(status)
                .font(.caption)
                .foregroundColor(.gray)

            TextField("Search products...", text: $query)
                .textFieldStyle(.roundedBorder)
                .padding(.vertical)

            Button(action: {
                Task { await performSearch() }
            }) {
                Text("Search")
                    .frame(maxWidth: .infinity)
                    .padding()
                    .background(session == nil ? Color.gray : Color.blue)
                    .foregroundColor(.white)
                    .cornerRadius(10)
            }
            .disabled(session == nil)

            Text("Results:")
                .font(.headline)
                .padding(.top)

            List(results, id: \.text) { hit in
                HStack {
                    Text(hit.text)
                    Spacer()
                    Text(String(format: "%.3f", hit.score))
                        .font(.caption.monospacedDigit())
                        .foregroundColor(.gray)
                }
            }

            if !checkLines.isEmpty {
                Text("Device check:")
                    .font(.headline)
                ScrollView {
                    Text(checkLines.joined(separator: "\n"))
                        .font(.caption.monospaced())
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .textSelection(.enabled)
                }
                .frame(maxHeight: 220)
            }
        }
        .padding()
        .task { await start() }
    }

    /// Every line also goes to stdout with a marker, so a console launch can collect the report.
    private func report(_ line: String) {
        checkLines.append(line)
        print("VECTORA_DEVICE_CHECK \(line)")
    }

    private func start() async {
        guard session == nil else { return }
        do {
            report("device \(DeviceInfo.model), iOS \(UIDevice.current.systemVersion), build \(DeviceInfo.buildConfiguration), model \(DeviceInfo.modelChoice)")
            let before = DeviceInfo.memoryFootprintMB()
            let opened: EmbeddingSession
            switch DeviceInfo.modelChoice {
            case "q8_0-packed":
                opened = try await EmbeddingSession.companion.openQ8Gguf(keepPacked: true)
            case "q8_0-expanded":
                opened = try await EmbeddingSession.companion.openQ8Gguf(keepPacked: false)
            case "f16":
                opened = try await EmbeddingSession.companion.openF16Gguf()
            default:
                opened = try await EmbeddingSession.companion.open()
            }
            let afterLoad = DeviceInfo.memoryFootprintMB()
            report(String(format: "load %.0f ms, %d dimensions", opened.loadMillis, opened.dimensions))
            report(String(format: "memory before load %.0f MB, after load %.0f MB", before, afterLoad))

            status = "Checking embeddings…"
            let check = try await opened.checkReferences()
            for r in check.results {
                report(String(format: "cosine %.7f  first %.1f ms  warm %.1f ms  %@", r.cosine, r.firstMillis, r.warmMillis, r.text))
            }
            report(String(format: "%d reference cases, lowest cosine %.7f, median warm embedding %.1f ms",
                          check.results.count, check.lowestCosine, check.medianWarmMillis))

            status = "Indexing products…"
            let indexMillis = try await opened.index(texts: products)
            report(String(format: "indexed %d products in %.0f ms", products.count, indexMillis.doubleValue))
            report(String(format: "memory now %.0f MB, peak %.0f MB", DeviceInfo.memoryFootprintMB(), DeviceInfo.peakMemoryFootprintMB()))

            session = opened
            status = "Ready"
            await performSearch()
            report("done")
        } catch {
            status = "Failed: \(error.localizedDescription)"
            report("FAILED \(error)")
        }
    }

    private func performSearch() async {
        guard let session else { return }
        status = "Searching for: \(query)"
        do {
            results = try await session.search(query: query, topK: 10)
            status = "Ready"
        } catch {
            status = "Search failed: \(error.localizedDescription)"
        }
    }
}
