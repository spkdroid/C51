package com.check.coupon.ui.location

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.check.coupon.R
import com.check.coupon.data.repository.NEARBY_RADIUS_KM
import com.check.coupon.ui.theme.CouponTheme
import kotlin.math.roundToInt

const val LOCATION_BANNER_TEST_TAG = "location_banner"

/**
 * Explains why the list isn't nearby offers, and offers the one action that fixes it. Shows nothing
 * when there's nothing to say: before access is known, and when nearby offers are showing (the
 * summary card above the list says so).
 */
@Composable
fun LocationBanner(
    status: LocationStatus,
    onAllowLocation: () -> Unit,
    onTurnOnLocation: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val radius = NEARBY_RADIUS_KM.roundToInt()
    val content = when (status) {
        LocationStatus.Unknown, is LocationStatus.Nearby -> return
        LocationStatus.Locating -> BannerContent(
            icon = R.drawable.ic_location_on,
            title = stringResource(R.string.location_finding),
            body = null,
            action = null,
        )
        LocationStatus.PermissionDenied -> BannerContent(
            icon = R.drawable.ic_location_off,
            title = stringResource(R.string.location_permission_title),
            body = stringResource(R.string.location_permission_denied, radius),
            action = stringResource(R.string.location_allow) to onAllowLocation,
        )
        LocationStatus.ServicesOff -> BannerContent(
            icon = R.drawable.ic_location_off,
            title = stringResource(R.string.location_services_off_title),
            body = stringResource(R.string.location_services_off),
            action = stringResource(R.string.location_turn_on) to onTurnOnLocation,
        )
        LocationStatus.Unavailable -> BannerContent(
            icon = R.drawable.ic_location_off,
            title = stringResource(R.string.location_unavailable_title),
            body = stringResource(R.string.location_unavailable),
            action = stringResource(R.string.location_try_again) to onRetry,
        )
    }

    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = MaterialTheme.shapes.large,
        modifier = modifier
            .fillMaxWidth()
            .testTag(LOCATION_BANNER_TEST_TAG),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 14.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.7f), CircleShape),
            ) {
                if (status == LocationStatus.Locating) {
                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                } else {
                    Icon(painterResource(content.icon), contentDescription = null, modifier = Modifier.size(20.dp))
                }
            }
            Column(
                Modifier
                    .weight(1f)
                    .padding(start = 14.dp),
            ) {
                Text(content.title, style = MaterialTheme.typography.titleSmall)
                content.body?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            content.action?.let { (label, onClick) ->
                Spacer(Modifier.width(8.dp))
                Button(onClick = onClick) { Text(label) }
            }
        }
    }
}

private data class BannerContent(
    @param:DrawableRes val icon: Int,
    val title: String,
    val body: String?,
    val action: Pair<String, () -> Unit>?,
)

@Preview
@Composable
private fun LocationBannerPreview() {
    CouponTheme {
        Column {
            LocationBanner(LocationStatus.PermissionDenied, {}, {}, {}, Modifier.padding(16.dp))
            LocationBanner(LocationStatus.Locating, {}, {}, {}, Modifier.padding(16.dp))
        }
    }
}
