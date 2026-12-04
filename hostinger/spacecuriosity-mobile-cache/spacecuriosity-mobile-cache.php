<?php
/**
 * Plugin Name: SpaceCuriosity Mobile Cache
 * Description: Publishes SpaceCuriosity app caches and sends optional Firebase push notifications for new articles.
 * Version: 1.3.2
 * Requires at least: 6.0
 * Requires PHP: 7.4
 * Author: SpaceCuriosity
 */

if ( ! defined( 'ABSPATH' ) ) {
	exit;
}

const SPACE_CURIOSITY_MOBILE_CACHE_HOOK = 'space_curiosity_mobile_cache_refresh';
const SPACE_CURIOSITY_MOBILE_CACHE_DIR = 'spacecuriosity-mobile-cache';
const SPACE_CURIOSITY_MOBILE_CACHE_FCM_OPTION = 'space_curiosity_mobile_cache_fcm';

add_filter( 'cron_schedules', 'space_curiosity_mobile_cache_schedule' );
add_action( SPACE_CURIOSITY_MOBILE_CACHE_HOOK, 'space_curiosity_mobile_cache_refresh' );
add_action( 'sc_launches_cache_updated', 'space_curiosity_mobile_cache_schedule_launch_sync', 10, 1 );
add_action( 'transition_post_status', 'space_curiosity_mobile_cache_maybe_notify_article', 20, 3 );
add_action( 'space_curiosity_mobile_cache_retry_article_push', 'space_curiosity_mobile_cache_retry_article_push', 10, 2 );
add_action( 'admin_post_space_curiosity_mobile_cache_retry_article', 'space_curiosity_mobile_cache_admin_retry_article' );
add_action( 'admin_menu', 'space_curiosity_mobile_cache_add_settings_page' );
add_action( 'admin_init', 'space_curiosity_mobile_cache_register_settings' );
register_activation_hook( __FILE__, 'space_curiosity_mobile_cache_activate' );
register_deactivation_hook( __FILE__, 'space_curiosity_mobile_cache_deactivate' );

function space_curiosity_mobile_cache_schedule( $schedules ) {
	$schedules['space_curiosity_every_15_minutes'] = array(
		'interval' => 15 * MINUTE_IN_SECONDS,
		'display'  => __( 'Every 15 minutes', 'spacecuriosity-mobile-cache' ),
	);
	return $schedules;
}

function space_curiosity_mobile_cache_activate() {
	if ( ! wp_next_scheduled( SPACE_CURIOSITY_MOBILE_CACHE_HOOK ) ) {
		wp_schedule_event( time() + 60, 'space_curiosity_every_15_minutes', SPACE_CURIOSITY_MOBILE_CACHE_HOOK );
	}
	// Seed the public files during activation so a new app install can use them immediately.
	space_curiosity_mobile_cache_refresh();
}

function space_curiosity_mobile_cache_deactivate() {
	wp_clear_scheduled_hook( SPACE_CURIOSITY_MOBILE_CACHE_HOOK );
}

function space_curiosity_mobile_cache_add_settings_page() {
	add_options_page(
		__( 'SpaceCuriosity Mobile Cache', 'spacecuriosity-mobile-cache' ),
		__( 'SpaceCuriosity Mobile Cache', 'spacecuriosity-mobile-cache' ),
		'manage_options',
		'spacecuriosity-mobile-cache',
		'space_curiosity_mobile_cache_render_settings_page'
	);
}

function space_curiosity_mobile_cache_register_settings() {
	register_setting(
		'space_curiosity_mobile_cache_settings',
		SPACE_CURIOSITY_MOBILE_CACHE_FCM_OPTION,
		array(
			'type'              => 'array',
			'sanitize_callback' => 'space_curiosity_mobile_cache_sanitize_fcm_settings',
			'default'           => array(),
		)
	);
}

function space_curiosity_mobile_cache_sanitize_fcm_settings( $input ) {
	$current = get_option( SPACE_CURIOSITY_MOBILE_CACHE_FCM_OPTION, array() );
	$current = is_array( $current ) ? $current : array();
	$raw_json = isset( $input['service_account_json'] ) ? trim( wp_unslash( $input['service_account_json'] ) ) : '';
	if ( '' === $raw_json ) {
		return $current;
	}

	$credentials = json_decode( $raw_json, true );
	if ( ! is_array( $credentials ) || empty( $credentials['project_id'] ) || empty( $credentials['client_email'] ) || empty( $credentials['private_key'] ) ) {
		add_settings_error(
			SPACE_CURIOSITY_MOBILE_CACHE_FCM_OPTION,
			'space_curiosity_invalid_fcm_credentials',
			__( 'The service-account JSON is not valid or is missing project_id, client_email, or private_key. Existing settings were kept.', 'spacecuriosity-mobile-cache' ),
			'error'
		);
		return $current;
	}

	return array(
		'project_id'          => sanitize_text_field( $credentials['project_id'] ),
		'service_account_json' => $raw_json,
	);
}

function space_curiosity_mobile_cache_render_settings_page() {
	if ( ! current_user_can( 'manage_options' ) ) {
		return;
	}
	$settings     = get_option( SPACE_CURIOSITY_MOBILE_CACHE_FCM_OPTION, array() );
	$configured   = is_array( $settings ) && ! empty( $settings['service_account_json'] ) && ! empty( $settings['project_id'] );
	$last_error   = get_option( 'space_curiosity_mobile_cache_fcm_last_error', '' );
	$last_sent    = (int) get_option( 'space_curiosity_mobile_cache_fcm_last_sent', 0 );
	$last_attempt = (int) get_option( 'space_curiosity_mobile_cache_fcm_last_attempt', 0 );
	$last_post    = (int) get_option( 'space_curiosity_mobile_cache_fcm_last_post', 0 );
	$latest_posts = get_posts( array(
		'post_type'              => 'post',
		'post_status'            => 'publish',
		'numberposts'            => 1,
		'orderby'                => 'date',
		'order'                  => 'DESC',
		'fields'                 => 'ids',
		'no_found_rows'          => true,
		'update_post_meta_cache' => false,
		'update_post_term_cache' => false,
	) );
	$retry_post_id = $latest_posts ? (int) $latest_posts[0] : $last_post;
	?>
	<div class="wrap">
		<h1><?php esc_html_e( 'SpaceCuriosity Mobile Cache', 'spacecuriosity-mobile-cache' ); ?></h1>
		<p><?php esc_html_e( 'The Android app continues to read articles and launch schedules from SpaceCuriosity. Firebase is used only to deliver optional new-article push notifications.', 'spacecuriosity-mobile-cache' ); ?></p>
		<p><strong><?php echo $configured ? esc_html__( 'Firebase article notifications are configured.', 'spacecuriosity-mobile-cache' ) : esc_html__( 'Firebase article notifications are not configured yet.', 'spacecuriosity-mobile-cache' ); ?></strong></p>
		<?php if ( $last_sent ) : ?>
			<p><?php printf( esc_html__( 'Last successful article alert: %1$s (post #%2$d).', 'spacecuriosity-mobile-cache' ), esc_html( wp_date( get_option( 'date_format' ) . ' ' . get_option( 'time_format' ), $last_sent ) ), $last_post ); ?></p>
		<?php else : ?>
			<p><?php esc_html_e( 'No successful article alert has been recorded yet.', 'spacecuriosity-mobile-cache' ); ?></p>
		<?php endif; ?>
		<?php if ( $last_attempt ) : ?>
			<p><?php printf( esc_html__( 'Most recent send attempt: %s.', 'spacecuriosity-mobile-cache' ), esc_html( wp_date( get_option( 'date_format' ) . ' ' . get_option( 'time_format' ), $last_attempt ) ) ); ?></p>
		<?php endif; ?>
		<?php if ( $last_error ) : ?>
			<div class="notice notice-error"><p><?php echo esc_html( $last_error ); ?></p></div>
		<?php endif; ?>
		<?php if ( isset( $_GET['sc_article_alert_retry'] ) ) : ?>
			<div class="notice notice-info"><p><?php esc_html_e( 'The retry was processed. Check the last attempt status above.', 'spacecuriosity-mobile-cache' ); ?></p></div>
		<?php endif; ?>
		<?php if ( $retry_post_id && get_post_status( $retry_post_id ) === 'publish' ) : ?>
			<form action="<?php echo esc_url( admin_url( 'admin-post.php' ) ); ?>" method="post">
				<input type="hidden" name="action" value="space_curiosity_mobile_cache_retry_article">
				<input type="hidden" name="post_id" value="<?php echo esc_attr( $retry_post_id ); ?>">
				<?php wp_nonce_field( 'space_curiosity_mobile_cache_retry_article_' . $retry_post_id ); ?>
				<?php submit_button( __( 'Send the latest article alert now', 'spacecuriosity-mobile-cache' ), 'secondary', 'submit', false ); ?>
				<p class="description"><?php printf( esc_html__( 'Sends “%s” to all app devices that enabled article alerts.', 'spacecuriosity-mobile-cache' ), esc_html( get_the_title( $retry_post_id ) ) ); ?></p>
			</form>
		<?php endif; ?>
		<form action="options.php" method="post">
			<?php settings_fields( 'space_curiosity_mobile_cache_settings' ); ?>
			<table class="form-table" role="presentation">
				<tr>
					<th scope="row"><label for="sc-mobile-cache-service-account"><?php esc_html_e( 'Firebase service-account JSON', 'spacecuriosity-mobile-cache' ); ?></label></th>
					<td>
						<textarea id="sc-mobile-cache-service-account" name="<?php echo esc_attr( SPACE_CURIOSITY_MOBILE_CACHE_FCM_OPTION ); ?>[service_account_json]" class="large-text code" rows="12" autocomplete="off" spellcheck="false" placeholder="<?php echo $configured ? esc_attr__( 'Credentials saved. Leave empty to keep them, or paste a replacement JSON file.', 'spacecuriosity-mobile-cache' ) : esc_attr__( 'Paste the Firebase service-account JSON here.', 'spacecuriosity-mobile-cache' ); ?>"></textarea>
						<p class="description"><?php esc_html_e( 'The key is stored in this site’s WordPress settings. Never add the service-account JSON to the app, a public folder, or Git.', 'spacecuriosity-mobile-cache' ); ?></p>
					</td>
				</tr>
			</table>
			<?php submit_button( __( 'Save Firebase settings', 'spacecuriosity-mobile-cache' ) ); ?>
		</form>
	</div>
	<?php
}

function space_curiosity_mobile_cache_schedule_launch_sync( $schedule ) {
	if ( ! is_array( $schedule ) || ! empty( $schedule['stale'] ) ) {
		return;
	}
	if ( get_transient( 'sc_mobile_cache_launch_sync_queued' ) ) {
		return;
	}
	set_transient( 'sc_mobile_cache_launch_sync_queued', 1, 15 * MINUTE_IN_SECONDS );
	if ( false === wp_schedule_single_event( time() + 30, SPACE_CURIOSITY_MOBILE_CACHE_HOOK ) ) {
		delete_transient( 'sc_mobile_cache_launch_sync_queued' );
	}
}

function space_curiosity_mobile_cache_refresh() {
	delete_transient( 'sc_mobile_cache_launch_sync_queued' );
	space_curiosity_mobile_cache_write_news();
	space_curiosity_mobile_cache_write_launch_page();
	update_option( 'space_curiosity_mobile_cache_last_attempt', time(), false );
}

function space_curiosity_mobile_cache_directory() {
	$uploads = wp_upload_dir();
	if ( ! empty( $uploads['error'] ) ) {
		return new WP_Error( 'sc_mobile_cache_uploads', $uploads['error'] );
	}

	$directory = trailingslashit( $uploads['basedir'] ) . SPACE_CURIOSITY_MOBILE_CACHE_DIR;
	if ( ! wp_mkdir_p( $directory ) ) {
		return new WP_Error( 'sc_mobile_cache_directory', 'Could not create the mobile cache directory.' );
	}

	space_curiosity_mobile_cache_write_file(
		$directory . '/.htaccess',
		"Options -Indexes\n<IfModule mod_headers.c>\n<FilesMatch \"^(news\\.json|launch-schedule\\.html|launches\\.json)$\">\nHeader set Cache-Control \"public, max-age=300, stale-while-revalidate=900\"\n</FilesMatch>\n</IfModule>\n"
	);
	return $directory;
}

function space_curiosity_mobile_cache_write_file( $path, $contents ) {
	$temp_path = $path . '.tmp-' . wp_generate_password( 8, false, false );
	$written   = file_put_contents( $temp_path, $contents, LOCK_EX );
	if ( false === $written ) {
		return new WP_Error( 'sc_mobile_cache_write', 'Could not write a cache file.' );
	}

	if ( ! rename( $temp_path, $path ) ) {
		@unlink( $temp_path );
		return new WP_Error( 'sc_mobile_cache_rename', 'Could not publish a cache file.' );
	}

	return true;
}

function space_curiosity_mobile_cache_write_news() {
	$directory = space_curiosity_mobile_cache_directory();
	if ( is_wp_error( $directory ) ) {
		return $directory;
	}

	$posts = get_posts(
		array(
			'post_type'              => 'post',
			'post_status'            => 'publish',
			'numberposts'            => 10,
			'orderby'                => 'date',
			'order'                  => 'DESC',
			'ignore_sticky_posts'    => true,
			'no_found_rows'          => true,
			'update_post_meta_cache' => false,
			'update_post_term_cache' => false,
		)
	);

	$items = array();
	foreach ( $posts as $post ) {
		$excerpt = get_the_excerpt( $post );
		$items[] = array(
			'id'      => (int) $post->ID,
			'date'    => get_post_time( DATE_W3C, true, $post ),
			'link'    => get_permalink( $post ),
			'title'   => array( 'rendered' => get_the_title( $post ) ),
			'excerpt' => array( 'rendered' => wp_trim_words( $excerpt, 55, '' ) ),
		);
	}

	$json = wp_json_encode( $items, JSON_UNESCAPED_SLASHES | JSON_UNESCAPED_UNICODE );
	if ( false === $json ) {
		return new WP_Error( 'sc_mobile_cache_json', 'Could not encode the published posts.' );
	}

	return space_curiosity_mobile_cache_write_file( $directory . '/news.json', $json );
}

function space_curiosity_mobile_cache_write_launch_page() {
	$directory = space_curiosity_mobile_cache_directory();
	if ( is_wp_error( $directory ) ) {
		return $directory;
	}

	$page_url = home_url( '/launch-schedule/' );
	$response = wp_remote_get(
		$page_url,
		array(
			'timeout'             => 25,
			'redirection'         => 3,
			'limit_response_size' => 8 * MB_IN_BYTES,
			'headers'             => array(
				'Accept'     => 'text/html',
				'User-Agent' => 'SpaceCuriosity-Mobile-Cache/1.0',
			),
		)
	);

	if ( is_wp_error( $response ) ) {
		return $response;
	}
	if ( 200 !== wp_remote_retrieve_response_code( $response ) ) {
		return new WP_Error( 'sc_mobile_cache_launch_status', 'The launch schedule did not return HTTP 200.' );
	}

	$html = wp_remote_retrieve_body( $response );
	if ( ! is_string( $html ) || strlen( $html ) < 1000 || false === stripos( $html, 'sc-launches' ) ) {
		return new WP_Error( 'sc_mobile_cache_launch_invalid', 'The launch schedule response was incomplete.' );
	}

	space_curiosity_mobile_cache_write_launches_json( $directory, $html );

	$base_tag = '<base href="' . esc_url( $page_url ) . '">';
	if ( preg_match( '/<head\b[^>]*>/i', $html ) ) {
		$html = preg_replace( '/(<head\b[^>]*>)/i', '$1' . $base_tag, $html, 1 );
	} else {
		$html = '<!doctype html><html><head><meta charset="utf-8">' . $base_tag . '</head><body>' . $html . '</body></html>';
	}

	return space_curiosity_mobile_cache_write_file( $directory . '/launch-schedule.html', $html );
}

/** Publish only launch records rendered by SpaceCuriosity's own launch schedule page. */
function space_curiosity_mobile_cache_write_launches_json( $directory, $html ) {
	if ( ! preg_match_all( '/<article\b([^>]*)>(.*?)<\/article>/is', $html, $matches, PREG_SET_ORDER ) ) {
		return new WP_Error( 'sc_mobile_cache_launches_empty', 'No launch cards were found in the SpaceCuriosity schedule.' );
	}

	$items = array();
	foreach ( $matches as $match ) {
		$opening = '<article ' . $match[1] . '>';
		$body    = $match[2];
		$id      = space_curiosity_mobile_cache_html_attribute( $opening, 'data-launch-id' );
		if ( ! $id ) {
			continue;
		}

		$title = '';
		if ( preg_match( '/<h[1-4]\b[^>]*>.*?<a\b[^>]*>(.*?)<\/a>.*?<\/h[1-4]>/is', $body, $title_match ) ) {
			$title = sanitize_text_field( html_entity_decode( wp_strip_all_tags( $title_match[1] ), ENT_QUOTES | ENT_HTML5, 'UTF-8' ) );
		}
		if ( '' === $title ) {
			continue;
		}

		$detail_url = esc_url_raw( space_curiosity_mobile_cache_html_attribute( $opening, 'data-launch-detail-url' ) );
		if ( 0 !== strpos( $detail_url, home_url( '/' ) ) ) {
			$detail_url = home_url( '/launch-schedule/' );
		}

		$time_tag = '';
		if ( preg_match( '/<time\b[^>]*>/i', $body, $time_match ) ) {
			$time_tag = $time_match[0];
		}
		$time_iso = space_curiosity_mobile_cache_html_attribute( $time_tag, 'data-sc-time' );
		$precise  = in_array( strtolower( space_curiosity_mobile_cache_html_attribute( $time_tag, 'data-sc-precise' ) ), array( '1', 'true', 'yes' ), true );
		$countdown_eligible = in_array( strtolower( space_curiosity_mobile_cache_html_attribute( $time_tag, 'data-sc-countdown-eligible' ) ), array( '1', 'true', 'yes' ), true );
		$timestamp = $precise && $time_iso ? strtotime( $time_iso ) : false;

		$status = strtolower( space_curiosity_mobile_cache_html_attribute( $opening, 'data-sc-status' ) );
		if ( ! $status ) {
			$status = strtolower( space_curiosity_mobile_cache_html_attribute( $opening, 'data-launch-status' ) );
		}
		$normalized_status = str_replace( array( ' ', '_' ), '-', $status );
		$is_live = in_array( $normalized_status, array( 'live', 'launching', 'liftoff', 'flight', 'in-flight', 'in-progress' ), true );
		$readiness = 'go' === $normalized_status
			? 'go'
			: ( in_array( $normalized_status, array( 'hold', 'held', 'scrub', 'scrubbed', 'postponed', 'delayed' ), true )
				? 'paused'
				: ( in_array( $normalized_status, array( 'tbd', 'tbc' ), true ) ? 'unconfirmed' : 'unreported' ) );

		$items[] = array(
			'id'                  => sanitize_text_field( $id ),
			'title'               => $title,
			'url'                 => $detail_url,
			'launch_time'         => false !== $timestamp ? gmdate( DATE_ATOM, $timestamp ) : '',
			'precise'             => false !== $timestamp,
			'time_precision'      => space_curiosity_mobile_cache_html_attribute( $time_tag, 'data-sc-time-precision' ),
			'status'              => $status ? sanitize_key( $status ) : 'scheduled',
			'readiness'           => $readiness,
			'countdown_eligible'  => false !== $timestamp && $countdown_eligible,
			'window_start'        => space_curiosity_mobile_cache_html_attribute( $opening, 'data-sc-window-start' ),
			'window_end'          => space_curiosity_mobile_cache_html_attribute( $opening, 'data-sc-window-end' ),
			'provider_updated_at' => space_curiosity_mobile_cache_html_attribute( $opening, 'data-sc-last-updated' ),
			'is_live'             => $is_live,
		);
	}

	$json = wp_json_encode(
		array(
			'source'       => 'SpaceCuriosity',
			'generated_at' => gmdate( DATE_ATOM ),
			'launches'     => $items,
		),
		JSON_UNESCAPED_SLASHES | JSON_UNESCAPED_UNICODE
	);
	if ( false === $json ) {
		return new WP_Error( 'sc_mobile_cache_launches_json', 'Could not encode the SpaceCuriosity launch schedule.' );
	}

	return space_curiosity_mobile_cache_write_file( $directory . '/launches.json', $json );
}

function space_curiosity_mobile_cache_html_attribute( $html, $attribute ) {
	if ( ! $html || ! preg_match( "/(?:^|\\s)" . preg_quote( $attribute, '/' ) . "\\s*=\\s*([\"'])(.*?)\\1/is", $html, $match ) ) {
		return '';
	}

	return html_entity_decode( $match[2], ENT_QUOTES | ENT_HTML5, 'UTF-8' );
}

/** Send one push to opted-in app users when a post first becomes public. */
function space_curiosity_mobile_cache_maybe_notify_article( $new_status, $old_status, $post ) {
	if ( 'publish' !== $new_status || 'publish' === $old_status || ! $post instanceof WP_Post || 'post' !== $post->post_type ) {
		return;
	}
	if ( wp_is_post_revision( $post->ID ) || wp_is_post_autosave( $post->ID ) || ! empty( $post->post_password ) ) {
		return;
	}
	space_curiosity_mobile_cache_attempt_article_push( $post->ID, 1 );
}

function space_curiosity_mobile_cache_retry_article_push( $post_id, $attempt ) {
	$post = get_post( $post_id );
	if ( $post instanceof WP_Post && 'publish' === $post->post_status && 'post' === $post->post_type ) {
		space_curiosity_mobile_cache_attempt_article_push( $post->ID, (int) $attempt );
	}
}

function space_curiosity_mobile_cache_attempt_article_push( $post_id, $attempt ) {
	$post = get_post( $post_id );
	if ( ! $post instanceof WP_Post || 'publish' !== $post->post_status || 'post' !== $post->post_type || get_post_meta( $post_id, '_sc_mobile_cache_fcm_sent', true ) ) {
		return;
	}
	update_option( 'space_curiosity_mobile_cache_fcm_last_attempt', time(), false );
	update_option( 'space_curiosity_mobile_cache_fcm_last_post', (int) $post_id, false );

	$title = sanitize_text_field( get_the_title( $post ) );
	$body  = sanitize_text_field( wp_trim_words( get_the_excerpt( $post ), 24, '…' ) );
	$url   = esc_url_raw( get_permalink( $post ) );
	if ( '' === $title || '' === $url ) {
		return;
	}
	if ( '' === $body ) {
		$body = __( 'Read the latest story from SpaceCuriosity.', 'spacecuriosity-mobile-cache' );
	}

	$result = space_curiosity_mobile_cache_send_article_push( $post->ID, $title, $body, $url );
	if ( is_wp_error( $result ) ) {
		update_option(
			'space_curiosity_mobile_cache_fcm_last_error',
			sanitize_text_field( $result->get_error_message() ),
			false
		);
		if ( $attempt < 3 ) {
			$args = array( (int) $post_id, (int) $attempt + 1 );
			if ( ! wp_next_scheduled( 'space_curiosity_mobile_cache_retry_article_push', $args ) ) {
				wp_schedule_single_event( time() + ( 5 * MINUTE_IN_SECONDS ), 'space_curiosity_mobile_cache_retry_article_push', $args );
			}
		}
		return;
	}

	update_post_meta( $post->ID, '_sc_mobile_cache_fcm_sent', time() );
	update_option( 'space_curiosity_mobile_cache_fcm_last_sent', time(), false );
	update_option( 'space_curiosity_mobile_cache_fcm_last_post', (int) $post_id, false );
	delete_option( 'space_curiosity_mobile_cache_fcm_last_error' );
}

function space_curiosity_mobile_cache_admin_retry_article() {
	if ( ! current_user_can( 'manage_options' ) ) {
		wp_die( esc_html__( 'You are not allowed to retry article notifications.', 'spacecuriosity-mobile-cache' ) );
	}
	$post_id = isset( $_POST['post_id'] ) ? absint( $_POST['post_id'] ) : 0;
	check_admin_referer( 'space_curiosity_mobile_cache_retry_article_' . $post_id );
	$post = get_post( $post_id );
	if ( $post instanceof WP_Post && 'publish' === $post->post_status && 'post' === $post->post_type ) {
		delete_post_meta( $post_id, '_sc_mobile_cache_fcm_sent' );
		space_curiosity_mobile_cache_attempt_article_push( $post_id, 1 );
	}
	wp_safe_redirect( admin_url( 'options-general.php?page=spacecuriosity-mobile-cache&sc_article_alert_retry=1' ) );
	exit;
}

function space_curiosity_mobile_cache_fcm_base64url( $value ) {
	return rtrim( strtr( base64_encode( $value ), '+/', '-_' ), '=' );
}

/** Create or reuse a short-lived OAuth access token for FCM HTTP v1. */
function space_curiosity_mobile_cache_fcm_access_token( $credentials ) {
	$cache_key = 'sc_mobile_cache_fcm_token_' . md5( $credentials['client_email'] . $credentials['project_id'] );
	$cached    = get_transient( $cache_key );
	if ( is_string( $cached ) && '' !== $cached ) {
		return $cached;
	}

	$now       = time();
	$token_uri = ! empty( $credentials['token_uri'] ) ? esc_url_raw( $credentials['token_uri'] ) : 'https://oauth2.googleapis.com/token';
	$header    = space_curiosity_mobile_cache_fcm_base64url( wp_json_encode( array( 'alg' => 'RS256', 'typ' => 'JWT' ) ) );
	$claims    = space_curiosity_mobile_cache_fcm_base64url(
		wp_json_encode(
			array(
				'iss'   => $credentials['client_email'],
				'scope' => 'https://www.googleapis.com/auth/firebase.messaging',
				'aud'   => $token_uri,
				'iat'   => $now,
				'exp'   => $now + 3600,
			)
		)
	);
	$unsigned = $header . '.' . $claims;
	// Discard unrelated OpenSSL errors, then normalize literal escaped newlines
	// in case the service-account JSON was re-escaped while being copied.
	while ( false !== openssl_error_string() ) {
		// Drain the error queue.
	}
	$private_key = str_replace(
		array( "\\r\\n", "\\n", "\\r" ),
		"\n",
		trim( $credentials['private_key'] )
	);
	$key = openssl_pkey_get_private( $private_key );
	if ( false === $key ) {
		$openssl_error = openssl_error_string();
		$detail = $openssl_error ? ' OpenSSL: ' . sanitize_text_field( $openssl_error ) : '';
		return new WP_Error(
			'sc_mobile_cache_fcm_key',
			'PHP OpenSSL could not parse the service-account private key.' . $detail
		);
	}
	if ( ! openssl_sign( $unsigned, $signature, $key, OPENSSL_ALGO_SHA256 ) ) {
		$openssl_error = openssl_error_string();
		$detail = $openssl_error ? ' OpenSSL: ' . sanitize_text_field( $openssl_error ) : '';
		return new WP_Error(
			'sc_mobile_cache_fcm_sign',
			'PHP OpenSSL loaded the private key but could not sign the FCM authorization token.' . $detail
		);
	}
	$assertion = $unsigned . '.' . space_curiosity_mobile_cache_fcm_base64url( $signature );
	$response  = wp_remote_post(
		$token_uri,
		array(
			'timeout'     => 20,
			'redirection' => 0,
			'headers'     => array( 'Content-Type' => 'application/x-www-form-urlencoded' ),
			'body'        => array(
				'grant_type' => 'urn:ietf:params:oauth:grant-type:jwt-bearer',
				'assertion'  => $assertion,
			),
		)
	);
	if ( is_wp_error( $response ) ) {
		return $response;
	}
	if ( 200 !== wp_remote_retrieve_response_code( $response ) ) {
		return new WP_Error( 'sc_mobile_cache_fcm_oauth', 'Google could not authorize the Firebase service account.' );
	}
	$token_body = json_decode( wp_remote_retrieve_body( $response ), true );
	if ( empty( $token_body['access_token'] ) ) {
		return new WP_Error( 'sc_mobile_cache_fcm_oauth_response', 'Google did not return an FCM access token.' );
	}
	$expires_in = isset( $token_body['expires_in'] ) ? max( 60, (int) $token_body['expires_in'] - 60 ) : 3300;
	set_transient( $cache_key, $token_body['access_token'], $expires_in );
	return $token_body['access_token'];
}

function space_curiosity_mobile_cache_send_article_push( $post_id, $title, $body, $url ) {
	$settings = get_option( SPACE_CURIOSITY_MOBILE_CACHE_FCM_OPTION, array() );
	if ( ! is_array( $settings ) || empty( $settings['service_account_json'] ) ) {
		return new WP_Error( 'sc_mobile_cache_fcm_unconfigured', 'Firebase article notifications are not configured in Settings > SpaceCuriosity Mobile Cache.' );
	}
	$credentials = json_decode( $settings['service_account_json'], true );
	if ( ! is_array( $credentials ) || empty( $credentials['project_id'] ) || empty( $credentials['client_email'] ) || empty( $credentials['private_key'] ) ) {
		return new WP_Error( 'sc_mobile_cache_fcm_credentials', 'The Firebase service-account JSON saved in WordPress is incomplete.' );
	}

	$access_token = space_curiosity_mobile_cache_fcm_access_token( $credentials );
	if ( is_wp_error( $access_token ) ) {
		return $access_token;
	}
	$endpoint = 'https://fcm.googleapis.com/v1/projects/' . rawurlencode( $credentials['project_id'] ) . '/messages:send';
	$message  = array(
		'message' => array(
			'topic'        => 'spacecuriosity_news',
			'data'         => array(
				'title'       => $title,
				'body'        => $body,
				'article_url' => $url,
				'post_id'     => (string) $post_id,
			),
			'android'      => array(
				'priority'     => 'HIGH',
				'notification' => array(
					'channel_id' => 'spacecuriosity_new_articles',
					'icon'       => 'ic_notification_spacecuriosity',
				),
			),
		),
	);
	$response = wp_remote_post(
		$endpoint,
		array(
			'timeout'     => 20,
			'redirection' => 0,
			'headers'     => array(
				'Authorization' => 'Bearer ' . $access_token,
				'Content-Type'  => 'application/json; charset=utf-8',
			),
			'body'        => wp_json_encode( $message ),
		)
	);
	if ( is_wp_error( $response ) ) {
		return $response;
	}
	if ( 200 !== wp_remote_retrieve_response_code( $response ) ) {
		$status = wp_remote_retrieve_response_code( $response );
		$body   = json_decode( wp_remote_retrieve_body( $response ), true );
		$detail = isset( $body['error']['message'] ) ? sanitize_text_field( $body['error']['message'] ) : 'Check Firebase project and service-account permissions.';
		return new WP_Error( 'sc_mobile_cache_fcm_send', sprintf( 'Firebase rejected the article notification (HTTP %1$d): %2$s', (int) $status, $detail ) );
	}
	return true;
}
