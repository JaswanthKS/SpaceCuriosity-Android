<?php
/**
 * Plugin Name: SpaceCuriosity Mobile Cache
 * Description: Publishes a compact, scheduled cache of SpaceCuriosity posts and the published launch schedule for the Android app.
 * Version: 1.1.0
 * Requires at least: 6.0
 * Requires PHP: 7.4
 * Author: SpaceCuriosity
 */

if ( ! defined( 'ABSPATH' ) ) {
	exit;
}

const SPACE_CURIOSITY_MOBILE_CACHE_HOOK = 'space_curiosity_mobile_cache_refresh';
const SPACE_CURIOSITY_MOBILE_CACHE_DIR = 'spacecuriosity-mobile-cache';

add_filter( 'cron_schedules', 'space_curiosity_mobile_cache_schedule' );
add_action( SPACE_CURIOSITY_MOBILE_CACHE_HOOK, 'space_curiosity_mobile_cache_refresh' );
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

function space_curiosity_mobile_cache_refresh() {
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
		$timestamp = $precise && $time_iso ? strtotime( $time_iso ) : false;

		$status = strtolower( space_curiosity_mobile_cache_html_attribute( $opening, 'data-sc-status' ) );
		if ( ! $status ) {
			$status = strtolower( space_curiosity_mobile_cache_html_attribute( $opening, 'data-launch-status' ) );
		}
		$is_live = in_array( $status, array( 'live', 'launching', 'liftoff', 'in-progress' ), true );

		$items[] = array(
			'id'            => sanitize_text_field( $id ),
			'title'         => $title,
			'url'           => $detail_url,
			'launch_time'   => false !== $timestamp ? gmdate( DATE_ATOM, $timestamp ) : '',
			'precise'       => false !== $timestamp,
			'status'        => $status ? sanitize_key( $status ) : 'scheduled',
			'is_live'       => $is_live,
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
