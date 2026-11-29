package aafatlink.repository;

import aafatlink.domain.account.AccountProfile;
import aafatlink.domain.auth.AuthSession;

/** Reads the database-authoritative account associated with an Auth session. */
@FunctionalInterface
public interface AccountRepository {
    AccountProfile findCurrentAccount(AuthSession session);
}
