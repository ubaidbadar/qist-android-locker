package pk.qist.device.fakes

import pk.qist.device.deviceadmin.DevicePolicy
import pk.qist.device.deviceadmin.PolicyResult

/** Records each policy call in order; [result] is what every call returns. */
class FakeDevicePolicy : DevicePolicy {
    var result: PolicyResult = PolicyResult.Applied
    var relinquishResult: PolicyResult? = null
    val calls = mutableListOf<String>()

    private fun record(name: String) = result.also { calls += name }

    var resetAllowed = false

    override fun factoryResetAllowed() = resetAllowed

    override fun protect(factoryResetAllowed: Boolean) = record("protect").also {
        if (it == PolicyResult.Applied) resetAllowed = factoryResetAllowed
    }

    override fun lock(factoryResetAllowed: Boolean) = record("lock").also {
        if (it == PolicyResult.Applied) resetAllowed = factoryResetAllowed
    }

    override fun unlock() = record("unlock")

    override fun release() = record("release")

    override fun relinquish() = (relinquishResult ?: result).also { calls += "relinquish" }
}
