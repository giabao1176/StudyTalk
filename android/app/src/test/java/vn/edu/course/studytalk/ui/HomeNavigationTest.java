package vn.edu.course.studytalk.ui;

import org.junit.Test;

import vn.edu.course.studytalk.ui.account.AccountViewModel.Session;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class HomeNavigationTest {
    @Test public void opensConversationsAfterSignInOrRestoringSession() {
        assertTrue(MainActivity.shouldOpenHome(Session.SIGNED_OUT, Session.VALID));
        assertTrue(MainActivity.shouldOpenHome(Session.CHECKING, Session.VALID));
        assertTrue(MainActivity.shouldOpenHome(Session.REJECTED, Session.VALID));
        assertFalse(MainActivity.shouldOpenHome(Session.SIGNED_OUT, Session.SIGNED_OUT));
        assertFalse(MainActivity.shouldOpenHome(Session.VALID, Session.VALID));
        assertFalse(MainActivity.shouldOpenHome(Session.OFFLINE, Session.VALID));
    }
}
