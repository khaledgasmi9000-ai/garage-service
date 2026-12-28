package com.garage.notification;

/** Plain text only: what a visitor typed can never become HTML. */
record Email(String to, String subject, String body) {

	private static final int MAX_SUBJECT = 150;

	Email {
		subject = subject.replaceAll("\\s+", " ").trim();
		if (subject.length() > MAX_SUBJECT) {
			subject = subject.substring(0, MAX_SUBJECT) + "…";
		}
	}

}
