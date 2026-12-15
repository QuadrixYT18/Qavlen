package de.quadrixyt.qavlen.menu.paper

import io.papermc.paper.ServerBuildInfo
import net.kyori.adventure.key.Key
import java.time.Instant
import java.util.Optional
import java.util.OptionalInt

public class TestServerBuildInfo : ServerBuildInfo {
    override fun brandId(): Key = ServerBuildInfo.BRAND_PAPER_ID

    override fun isBrandCompatible(brandId: Key): Boolean = brandId == ServerBuildInfo.BRAND_PAPER_ID

    override fun brandName(): String = "Paper test server"

    override fun minecraftVersionId(): String = "test"

    override fun minecraftVersionName(): String = "test"

    override fun buildNumber(): OptionalInt = OptionalInt.empty()

    override fun buildTime(): Instant = Instant.EPOCH

    override fun gitBranch(): Optional<String> = Optional.empty()

    override fun gitCommit(): Optional<String> = Optional.empty()

    override fun asString(representation: ServerBuildInfo.StringRepresentation): String = "Paper test server"
}
