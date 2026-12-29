package com.isp.service;

import com.isp.dao.JournalDao;
import com.isp.model.JournalActivite;
import com.isp.security.Permission;
import com.isp.security.Session;

import java.time.LocalDateTime;
import java.util.List;

/** Journal d'activité : trace qui a fait quoi, et quand. */
public class JournalService {

    private static final JournalDao DAO = new JournalDao();

    /** Enregistre une action au nom de l'utilisateur connecté. */
    public static void log(String action) {
        DAO.insert(Session.userId(), action, LocalDateTime.now());
    }

    public List<JournalActivite> recent(int limit) {
        Session.require(Permission.DASHBOARD_VIEW);
        if (Session.isClient()) {
            return List.of();
        }
        return DAO.findRecent(limit);
    }

    public List<JournalActivite> findAll() {
        Session.require(Permission.JOURNAL_VIEW);
        return DAO.findRecent(5000);
    }
}
