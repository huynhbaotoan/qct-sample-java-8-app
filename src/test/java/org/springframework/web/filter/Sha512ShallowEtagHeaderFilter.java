package org.springframework.web.filter;

import com.google.common.hash.HashCode;
import com.google.common.hash.Hashing;

/**
 * Extension of {@link ShallowEtagHeaderFilter} that uses SHA-512 for ETag generation.
 */
public class Sha512ShallowEtagHeaderFilter extends ShallowEtagHeaderFilter {

	/**
	 * Generates an ETag header value from the given response body byte array.
	 * Uses SHA-512 instead of the default algorithm.
	 */
	protected String generateETagHeaderValue(byte[] responseBody) {
		final HashCode hash = Hashing.sha512().hashBytes(responseBody);
		return "\"" + hash + "\"";
	}
}
