package pk.qist.device.fakes

import pk.qist.device.deviceadmin.DevicePolicy
import pk.qist.device.deviceadmin.PolicyResult

/** Records each policy call in order; [result] is what every call returns. */
class FakeDevicePolicy : DevicePolicy {
    var result: PolicyResult = PolicyResult.Applied
    val calls = mutableListOf<String>()

    private fun record(name: String) = result.also { calls += name }

    var resetAllowed = true

    override fun factoryResetAllowed() = resetAllowed

    override fun protect() = record("protect").also { if (it == PolicyResult.Applied) resetAllowed = false }

    override fun lock() = record("lock").also { if (it == PolicyResult.Applied) resetAllowed = false }

    override fun unlock() = record("unlock")

    override fun release() = record("release").also { if (it == PolicyResult.Applied) resetAllowed = true }
}
