package vn.edu.course.studytalk.ui;

import org.junit.Test;

import vn.edu.course.studytalk.ui.account.AccountViewModel.Session;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class HomeNavigationTest {
    @Test public void opensConversationsAfterSignInOrRestoringSession() {
        assertTrue(MainActivity.shouldOpenChat(Session.SIGNED_OUT, Session.VALID));
        assertTrue(MainActivity.shouldOpenChat(Session.CHECKING, Session.VALID));
        assertTrue(MainActivity.shouldOpenChat(Session.REJECTED, Session.VALID));
        assertFalse(MainActivity.shouldOpenChat(Session.SIGNED_OUT, Session.SIGNED_OUT));
        assertFalse(MainActivity.shouldOpenChat(Session.VALID, Session.VALID));
        assertFalse(MainActivity.shouldOpenChat(Session.OFFLINE, Session.VALID));
    }
}
