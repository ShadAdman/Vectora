import Foundation

enum DeviceInfo {
    /// Hardware identifier, for example "iPad13,4".
    static var model: String {
        var size = 0
        sysctlbyname("hw.machine", nil, &size, nil, 0)
        var machine = [CChar](repeating: 0, count: size)
        sysctlbyname("hw.machine", &machine, &size, nil, 0)
        return String(cString: machine)
    }

    /// Which model to load: "fp32" (default), "q8_0-packed", "q8_0-expanded" or "f16".
    /// Set with the launch argument `-vectoraModel <name>`.
    static var modelChoice: String {
        UserDefaults.standard.string(forKey: "vectoraModel") ?? "fp32"
    }

    static var buildConfiguration: String {
        #if DEBUG
        return "Debug"
        #else
        return "Release"
        #endif
    }

    /// The app's physical memory footprint, the number iOS uses for its memory limit.
    static func memoryFootprintMB() -> Double {
        vmInfo().map { Double($0.phys_footprint) / 1_048_576 } ?? -1
    }

    static func peakMemoryFootprintMB() -> Double {
        vmInfo().map { Double($0.ledger_phys_footprint_peak) / 1_048_576 } ?? -1
    }

    private static func vmInfo() -> task_vm_info_data_t? {
        var info = task_vm_info_data_t()
        var count = mach_msg_type_number_t(MemoryLayout<task_vm_info_data_t>.size / MemoryLayout<natural_t>.size)
        let result = withUnsafeMutablePointer(to: &info) {
            $0.withMemoryRebound(to: integer_t.self, capacity: Int(count)) {
                task_info(mach_task_self_, task_flavor_t(TASK_VM_INFO), $0, &count)
            }
        }
        return result == KERN_SUCCESS ? info : nil
    }
}
