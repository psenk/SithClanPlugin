/*
 * Copyright (c) 2026, Kyanize
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *    list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDER OR CONTRIBUTORS BE LIABLE FOR
 * ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 * (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
 * LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND
 * ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */

package sithclanplugin.ui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.net.URL;
import java.time.LocalDate;
import java.time.Period;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.concurrent.ScheduledExecutorService;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.event.HyperlinkEvent;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.inject.Inject;
import com.google.inject.Singleton;

import lombok.extern.slf4j.Slf4j;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.PluginPanel;
import net.runelite.client.util.ImageUtil;
import net.runelite.client.util.LinkBrowser;
import okhttp3.OkHttpClient;
import sithclanplugin.members.SithClanMember;
import sithclanplugin.members.SithClanMemberRoster;
import sithclanplugin.util.SithClanConstants;
import sithclanplugin.util.SithClanState;
import sithclanplugin.util.SithClanUtil;

// refactored july 14

@Slf4j
@Singleton
public class SithClanMembersPanel extends JPanel
{
    @Inject
    private OkHttpClient httpClient;

    @Inject
    private Gson gson;

    @Inject
    private ScheduledExecutorService executor;

    @Inject
    private SithClanState state;

    @Inject
    private SithClanMemberRoster memberRoster;

    private final Icon[] rankIcons;
    private final JLabel rosterDateLabel;
    private final JLabel statusLabel;
    private final JPanel statusPanel;
    private final JTextField searchMemberTextField;
    private final JButton searchMemberButton;
    private final JButton showAllMembersButton;
    private final JButton refreshRosterButton;
    private final JButton editAboutMeButton;
    private final JTextArea aboutMeTextArea;
    private final JLabel aboutMeCharCount;
    private final JPanel aboutMePanel;
    private final JPanel membersAreaPanel;
    private final JScrollPane membersAreaScrollPane;
    private final JLabel membersAreaLabel;

    private ArrayList<SithClanMember> rosterList;
    private int pageIndex;
    private boolean isLoading;
    private Map<String, String> aboutMeCache = null;

    private static final String MEMBERS_PANEL_TITLE = "Sith Member Info";
    private static final String MEMBERS_SEARCH_BUTTON = "Search Members";
    private static final String MEMBERS_SHOW_ALL_BUTTON = "Show All Members";
    private static final String MEMBERS_REFRESH_ROSTER_BUTTON = "Refresh Roster";
    private static final String ABOUT_ME_BUTTON = "Edit My About Me";
    private static final String MEMBERS_AREA_LABEL = "Member(s)";
    private static final String RATE_LIMITED_WARNING = "Try again in a few minutes.";
    private static final String ROSTER_UNOBTAINABLE_WARNING = "Unable to obtain roster.";
    private static final String BLANK_SEARCH_VALUE = "Please input a value to search.";
    private static final String MEMBER_DOES_NOT_EXIST = "Member does not exist!";
    private static final String ROSTER_DATE_PREFIX = "Roster last updated on "; // trailing space intentional
    private static final String ABOUT_ME_INSTRUCTIONS = "<html><center>Edit your About Me (max 200 characters)</center></html>";
    private static final String ABOUT_ME_SAVE = "Save";
    private static final String ABOUT_ME_CANCEL = "Cancel";
    private static final String ABOUT_ME_LOAD_FAILED = "Unable to load About Me.";
    private static final String ABOUT_ME_FAILED = "Save failed.  Please try again.";
    private static final String ABOUT_ME_SUCCESSFUL = "About me saved successfully.";
    private static final String MEMBER_RANK = "<u>Rank</u>: "; // trailing space intentional
    private static final String MEMBER_CREDITS = " Imperial Credits"; // leading space intentional
    private static final String MEMBER_PROMOTED = "<u>Promoted On</u>: "; // trailing space intentional
    private static final String MEMBER_TO_PROMOTE = "<u>To Promote</u>: "; // trailing space intentional
    private static final String MEMBER_NONE_NEEDED = "None! Coming soon..";
    private static final String MEMBER_JOINED = "<u>Joined</u>: "; // trailing space intentional
    private static final String MEMBER_TIME_IN_CLAN = "<u>Time in clan</u>: "; // trailing space intentional
    private static final String MEMBER_ALT = "<u>Alt</u>: "; // trailing space intentional
    private static final String LINK_BLOCKED = "Link has been blocked.";
    private static final String BROWSER_CONFIRMATION = "Open this link in your browser?\n\n";
    private static final String BROWSER_POPUP_TITLE = "Open Link?";
    private static final String MEMBER_UNKNOWN = "Unknown";
    private static final String SENATE_MEMBER = "Senate Member";
    private static final int AVATAR_SIZE = 64;
    private static final int PAGE_SIZE = 6;
    private static final int ABOUT_ME_LENGTH = 200;
    private static final int ABOUT_ME_WIDTH = PluginPanel.PANEL_WIDTH - 35;
    private static final int SCROLL_PANE_HEIGHT = 150;
    private static final int MEMBERS_AREA_SCROLL_PANE_HEIGHT = 600;
    private static final int LABEL_WRAP_WIDTH = PluginPanel.PANEL_WIDTH - AVATAR_SIZE - 50;

    SithClanMembersPanel()
    {
        // rank icons
        rankIcons = new Icon[SithClanConstants.RANK_ICON_PATHS.length];
        for (int i = 0; i < SithClanConstants.RANK_ICON_PATHS.length; i++)
        {
            rankIcons[i] = new ImageIcon(
                    ImageUtil.loadImageResource(getClass(), SithClanConstants.RANK_ICON_PATHS[i]));
        }

        this.setLayout(new BorderLayout());

        JLabel membersPanelLabel = new JLabel(MEMBERS_PANEL_TITLE);
        membersPanelLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        // shows status and error messages
        statusLabel = SithClanUtil.createStatusLabel();
        statusPanel = SithClanUtil.createStatusPanel(statusLabel);

        rosterDateLabel = SithClanUtil.createStatusLabel();
        statusPanel.add(rosterDateLabel);
        statusPanel.add(Box.createRigidArea(new Dimension(0, 5)));

        searchMemberTextField = new JTextField();

        // highlights all text when box focused
        SithClanUtil.attachSelectAllOnFocus(searchMemberTextField);

        JPanel buttonContainer = new JPanel(new FlowLayout(FlowLayout.CENTER));
        JPanel buttonPanel = new JPanel();
        buttonPanel.setLayout(new BoxLayout(buttonPanel, BoxLayout.Y_AXIS));

        searchMemberButton = createButton(MEMBERS_SEARCH_BUTTON);
        showAllMembersButton = createButton(MEMBERS_SHOW_ALL_BUTTON);
        refreshRosterButton = createButton(MEMBERS_REFRESH_ROSTER_BUTTON);
        editAboutMeButton = createButton(ABOUT_ME_BUTTON);
        editAboutMeButton.setVisible(false);

        // edit about me ui
        aboutMeTextArea = new JTextArea();
        aboutMeCharCount = new JLabel("0/" + ABOUT_ME_LENGTH);
        aboutMePanel = buildEditAboutMePanel();
        aboutMePanel.setVisible(false);

        buttonPanel.add(searchMemberButton);
        buttonPanel.add(Box.createRigidArea(new Dimension(0, 5)));
        buttonPanel.add(showAllMembersButton);
        buttonPanel.add(Box.createRigidArea(new Dimension(0, 5)));
        buttonPanel.add(refreshRosterButton);
        buttonPanel.add(Box.createRigidArea(new Dimension(0, 5)));
        buttonPanel.add(editAboutMeButton);
        buttonContainer.add(buttonPanel);

        // contains search area and buttons
        JPanel topPanel = new JPanel();
        topPanel.setLayout(new BoxLayout(topPanel, BoxLayout.Y_AXIS));
        topPanel.add(membersPanelLabel);
        topPanel.add(Box.createRigidArea(new Dimension(0, 10)));
        topPanel.add(statusPanel);
        topPanel.add(searchMemberTextField);
        topPanel.add(Box.createRigidArea(new Dimension(0, 10)));
        topPanel.add(buttonContainer);
        topPanel.add(Box.createRigidArea(new Dimension(0, 10)));

        this.add(topPanel, BorderLayout.NORTH);

        // members display area
        membersAreaLabel = new JLabel(MEMBERS_AREA_LABEL);
        membersAreaLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        membersAreaPanel = new JPanel();
        membersAreaPanel.setLayout(new BoxLayout(membersAreaPanel, BoxLayout.Y_AXIS));
        membersAreaPanel.setVisible(true);
        membersAreaPanel.setOpaque(true);
        membersAreaPanel.setAlignmentX(Component.CENTER_ALIGNMENT);

        membersAreaScrollPane = SithClanUtil.createScrollPane(membersAreaPanel, MEMBERS_AREA_SCROLL_PANE_HEIGHT);

        // members label and scroll pane
        JPanel bottomPanel = new JPanel();
        bottomPanel.setLayout(new BoxLayout(bottomPanel, BoxLayout.Y_AXIS));
        bottomPanel.add(aboutMePanel);
        bottomPanel.add(Box.createRigidArea(new Dimension(0, 5)));
        bottomPanel.add(membersAreaLabel);
        bottomPanel.add(Box.createRigidArea(new Dimension(0, 5)));
        bottomPanel.add(membersAreaScrollPane);

        this.add(bottomPanel, BorderLayout.CENTER);

        // get member action
        searchMemberButton.addActionListener(e ->
        {
            executor.submit(() ->
            {
                // get roster and about me if needed
                fetchRosterIfNeeded();
                fetchAboutMeCacheIfNeeded();

                String searchValue = searchMemberTextField.getText().trim();

                // if search is empty
                if (searchValue.isBlank())
                {
                    SwingUtilities.invokeLater(() -> showErrorMessage(BLANK_SEARCH_VALUE));
                    return;
                }

                // get member
                ArrayList<SithClanMember> members = memberRoster.getMembersBySubstring(searchValue.toLowerCase());
                SwingUtilities.invokeLater(() ->
                {
                    dismissAboutMePanel();

                    if (members.isEmpty())
                    {
                        showErrorMessage(MEMBER_DOES_NOT_EXIST);
                    } else if (members.size() == 1)
                    {
                        updateRosterDateLabel(memberRoster.getDateRosterPosted());
                        displaySingleMember(members.get(0));
                    } else
                    {
                        updateRosterDateLabel(memberRoster.getDateRosterPosted());
                        displayAllMembers(members);
                    }
                });
            });
        });

        // show all members action
        showAllMembersButton.addActionListener(e ->
        {
            executor.submit(() ->
            {
                fetchRosterIfNeeded();
                fetchAboutMeCacheIfNeeded();

                // get all members
                SwingUtilities.invokeLater(() ->
                {
                    dismissAboutMePanel();
                    updateRosterDateLabel(memberRoster.getDateRosterPosted());
                    displayAllMembers(memberRoster.getRoster().values());
                });
            });
        });

        // refresh roster action
        refreshRosterButton.addActionListener(e ->
        {
            executor.submit(() ->
            {
                int status = memberRoster.parseRosterFromGet();

                if (status != SithClanConstants.STATUS_OK)
                {
                    SwingUtilities.invokeLater(() -> handleRosterStatus(status));
                    return;
                }

                aboutMeCache = null;
                fetchAboutMeCacheIfNeeded();

                SwingUtilities.invokeLater(() ->
                {
                    dismissAboutMePanel();
                    updateRosterDateLabel(memberRoster.getDateRosterPosted());
                    displayAllMembers(memberRoster.getRoster().values());
                });
            });
        });

        // edit about me action
        editAboutMeButton.addActionListener(e ->
        {
            
            // fetch existing about me
            executor.submit(() ->
            {
                String existingAboutMe = fetchAboutMe(state.getPlayerName());
                SwingUtilities.invokeLater(() ->
                {
                    if (existingAboutMe == null) {
                        showErrorMessage(ABOUT_ME_LOAD_FAILED);
                        return;
                    }
                    
                    aboutMeTextArea.setText(existingAboutMe);
                    aboutMeCharCount.setText(existingAboutMe.length() + "/" + ABOUT_ME_LENGTH);

                    // hide members area, show about me ui
                    membersAreaLabel.setVisible(false);
                    membersAreaScrollPane.setVisible(false);
                    aboutMePanel.setVisible(true);
                });
            });
        });

        // pagination for showing all members
        JScrollBar membersAreaScrollBar = membersAreaScrollPane.getVerticalScrollBar();
        membersAreaScrollBar.addAdjustmentListener(e ->
        {
            // if already loading stop
            if (isLoading)
            {
                return;
            }
            // if no list or everything loaded
            if (rosterList == null || pageIndex >= rosterList.size())
            {
                return;
            }
            // load next page if at the bottom
            if (membersAreaScrollBar.getValue() + membersAreaScrollBar.getVisibleAmount() >= membersAreaScrollBar
                    .getMaximum())
            {
                loadNextPage();
            }
        });

        this.setVisible(true);
    }

    /**
     * DISPLAY FUNCTIONS
     */

    /**
     * Add single member card to panel
     * 
     * @param member
     *                   SithClanMember member to display
     */
    private void displaySingleMember(SithClanMember member)
    {
        membersAreaPanel.removeAll();
        rosterList = null;
        pageIndex = 0;

        JPanel singleMemberPanel = buildMemberCard(member);

        membersAreaPanel.add(singleMemberPanel);
        membersAreaPanel.revalidate();
        membersAreaPanel.repaint();
    }

    /**
     * Lazily add all member cards to panel
     * 
     * @param memberRoster
     *                         Collection list of all clan members
     */
    private void displayAllMembers(Collection<SithClanMember> memberRoster)
    {
        membersAreaPanel.removeAll();

        // sort roster by clan rank descending
        rosterList = new ArrayList<>(new LinkedHashSet<>(memberRoster));
        rosterList.sort(Comparator.comparingInt(SithClanMember::getMemberRank).reversed()
                .thenComparing(SithClanMember::getMemberName));

        // reset pagination and load first page
        pageIndex = 0;
        loadNextPage();
    }

    /**
     * Load next page in member roster
     */
    private void loadNextPage()
    {
        int pageEnd = Math.min(pageIndex + PAGE_SIZE, rosterList.size());

        isLoading = true;
        // create member cards and display page
        for (int i = pageIndex; i < pageEnd; i++)
        {
            membersAreaPanel.add(buildMemberCard(rosterList.get(i)));
        }
        pageIndex = pageEnd;
        membersAreaPanel.revalidate();
        membersAreaPanel.repaint();
        isLoading = false;
    }

    /**
     * CREATE FUNCTIONS
     */

    /**
     * Create panel to edit members about me
     * 
     * @return JPanel edit about me ui
     */
    private JPanel buildEditAboutMePanel()
    {
        JPanel editPanel = new JPanel();
        editPanel.setLayout(new BoxLayout(editPanel, BoxLayout.Y_AXIS));

        // default instructions
        JLabel instructions = new JLabel(ABOUT_ME_INSTRUCTIONS);
        instructions.setAlignmentX(Component.CENTER_ALIGNMENT);

        aboutMeTextArea.setLineWrap(true);
        aboutMeTextArea.setWrapStyleWord(true);
        aboutMeTextArea.setRows(7);

        JScrollPane aboutMeScrollPane = new JScrollPane(aboutMeTextArea);
        aboutMeScrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);
        aboutMeScrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        aboutMeScrollPane.setMaximumSize(new Dimension(Short.MAX_VALUE, SCROLL_PANE_HEIGHT));
        aboutMeScrollPane.setAlignmentX(Component.CENTER_ALIGNMENT);

        JPanel charCountRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        charCountRow.setVisible(true);
        charCountRow.setOpaque(false);
        charCountRow
                .setMaximumSize(new Dimension(Short.MAX_VALUE, aboutMeCharCount.getPreferredSize().height));
        charCountRow.add(aboutMeCharCount);

        // update character count dynamically
        aboutMeTextArea.getDocument().addDocumentListener(new DocumentListener()
        {
            @Override
            public void insertUpdate(DocumentEvent e)
            {
                updateCount();
            }

            @Override
            public void removeUpdate(DocumentEvent e)
            {
                updateCount();
            }

            @Override
            public void changedUpdate(DocumentEvent e)
            {
                updateCount();
            }

            /**
             * Updates character count number
             */
            private void updateCount()
            {
                // get current length
                int len = aboutMeTextArea.getText().length();
                if (len > ABOUT_ME_LENGTH)
                {
                    SwingUtilities
                            .invokeLater(() -> aboutMeTextArea
                                    .setText(aboutMeTextArea.getText().substring(0, ABOUT_ME_LENGTH)));
                    len = ABOUT_ME_LENGTH;
                }
                final int finalLen = len;
                SwingUtilities.invokeLater(() -> aboutMeCharCount.setText(finalLen + "/" + ABOUT_ME_LENGTH));
            }
        });

        JButton saveButton = new JButton(ABOUT_ME_SAVE);
        JButton cancelButton = new JButton(ABOUT_ME_CANCEL);

        // button container
        JPanel buttonRow = new JPanel();
        buttonRow.setLayout(new BoxLayout(buttonRow, BoxLayout.X_AXIS));
        buttonRow.setAlignmentX(Component.CENTER_ALIGNMENT);
        buttonRow.setOpaque(false);
        buttonRow.add(saveButton);
        buttonRow.add(Box.createRigidArea(new Dimension(5, 0)));
        buttonRow.add(cancelButton);

        // save action
        saveButton.addActionListener(e ->
        {
            String aboutMeText = aboutMeTextArea.getText().trim();
            executor.submit(() ->
            {
                boolean success = submitAboutMe(state.getPlayerName(), aboutMeText);
                SwingUtilities.invokeLater(() ->
                {
                    if (success)
                    {
                        aboutMeCache = null;
                        statusLabel.setText(ABOUT_ME_SUCCESSFUL);
                        SithClanUtil.statusTimer(statusLabel);
                        dismissAboutMePanel();
                    } else
                    {
                        showErrorMessage(ABOUT_ME_FAILED);
                    }
                });
            });
        });

        // cancel action
        cancelButton.addActionListener(e ->
        {
            dismissAboutMePanel();
        });

        editPanel.add(instructions);
        editPanel.add(Box.createRigidArea(new Dimension(0, 5)));
        editPanel.add(aboutMeScrollPane);
        editPanel.add(Box.createRigidArea(new Dimension(0, 5)));
        editPanel.add(charCountRow);
        editPanel.add(Box.createRigidArea(new Dimension(0, 5)));
        editPanel.add(buttonRow);

        editPanel.setMaximumSize(new Dimension(Short.MAX_VALUE, editPanel.getPreferredSize().height));

        return editPanel;
    }

    /**
     * Create a single member card
     * 
     * @param member
     *                   SithClanMember member in card
     * @return JPanel completed member card
     */
    private JPanel buildMemberCard(SithClanMember member)
    {
        JPanel memberCard = new JPanel();
        memberCard.setLayout(new BoxLayout(memberCard, BoxLayout.Y_AXIS));
        memberCard.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 1, 1, 1, ColorScheme.BORDER_COLOR),
                BorderFactory.createEmptyBorder(15, 1, 4, 1)));
        memberCard.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        memberCard.setOpaque(true);
        memberCard.setVisible(true);

        // container for avatar and member info
        JPanel memberInfo = new JPanel();
        memberInfo.setLayout(new BoxLayout(memberInfo, BoxLayout.X_AXIS));
        memberInfo.setAlignmentX(Component.LEFT_ALIGNMENT);
        memberInfo.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        memberInfo.setOpaque(true);
        memberInfo.setVisible(true);

        JPanel memberAvatar = new JPanel(); // currently rank icon
        String memberName = member.getMemberName();
        int memberRankInt = member.getMemberRank();
        int memberCreditsInt = member.getMemberCredits();
        String memberLastPromotionDate = member.getMemberDatePromoted();

        memberAvatar.setLayout(new BorderLayout());
        memberAvatar.setAlignmentY(Component.CENTER_ALIGNMENT);
        memberAvatar.setPreferredSize(new Dimension(AVATAR_SIZE, AVATAR_SIZE));
        memberAvatar.setMaximumSize(new Dimension(AVATAR_SIZE, AVATAR_SIZE));
        memberAvatar.setOpaque(false);

        JLabel avatar;
        // gold key rank
        if (memberRankInt == 15 && memberName.equalsIgnoreCase(SithClanConstants.CURRENT_GOLD_KEY))
        {
            avatar = new JLabel(rankIcons[15]);
        } else
        {
            avatar = new JLabel(rankIcons[memberRankInt - 1]);
        }
        memberAvatar.add(avatar, BorderLayout.CENTER);
        memberInfo.add(memberAvatar);

        // member info container
        JPanel rightPanel = new JPanel();
        rightPanel.setAlignmentY(Component.CENTER_ALIGNMENT);
        rightPanel.setBackground(ColorScheme.DARKER_GRAY_COLOR);
        rightPanel.setLayout(new BoxLayout(rightPanel, BoxLayout.Y_AXIS));

        JLabel memberNameLabel = new JLabel(memberName);
        memberNameLabel.setFont(getFont().deriveFont(Font.BOLD, 16f));
        rightPanel.add(memberNameLabel);

        // senate member
        if (memberRankInt <= 15 && memberRankInt >= 13)
        {
            rightPanel.add(new JLabel("<html><b>" + SENATE_MEMBER + "</b></html>"));
        }

        rightPanel
                .add(new JLabel(SithClanUtil.wrapLabelWidth(LABEL_WRAP_WIDTH,
                        MEMBER_RANK + SithClanConstants.CLAN_RANKS[memberRankInt - 1])));

        rightPanel.add(new JLabel(SithClanUtil.wrapLabelWidth(LABEL_WRAP_WIDTH, memberCreditsInt + MEMBER_CREDITS)));

        rightPanel.add(new JLabel(SithClanUtil.wrapLabelWidth(LABEL_WRAP_WIDTH,
                MEMBER_PROMOTED + (memberLastPromotionDate == null ? MEMBER_UNKNOWN : memberLastPromotionDate))));

        // until next promotion
        // sith marauder and below
        if (memberRankInt <= 10)
        {
            int creditsNeeded = SithClanConstants.CREDITS_TO_PROMOTE[memberRankInt] - memberCreditsInt;
            if (creditsNeeded > 0)
            {
                rightPanel.add(new JLabel(
                        SithClanUtil.wrapLabelWidth(LABEL_WRAP_WIDTH, MEMBER_TO_PROMOTE + creditsNeeded + " credits")));
            } else
            {
                if (memberRankInt >= 5 && memberRankInt <= 10)
                {
                    JLabel daysUntilPromotion;
                    if (memberLastPromotionDate == null)
                    {
                        daysUntilPromotion = new JLabel(
                                SithClanUtil.wrapLabelWidth(LABEL_WRAP_WIDTH, MEMBER_TO_PROMOTE + MEMBER_UNKNOWN));
                    } else
                    {
                        long daysInRank = ChronoUnit.DAYS.between(
                                LocalDate.parse(memberLastPromotionDate, SithClanConstants.SHORT_DATE_FORMATTER),
                                LocalDate.now());
                        long daysNeeded = SithClanConstants.DAYS_TO_PROMOTE[memberRankInt - 1] - daysInRank;
                        if (daysNeeded <= 0)
                        {
                            daysUntilPromotion = new JLabel(SithClanUtil.wrapLabelWidth(LABEL_WRAP_WIDTH,
                                    MEMBER_TO_PROMOTE + MEMBER_NONE_NEEDED));
                        } else
                        {
                            daysUntilPromotion = new JLabel(SithClanUtil.wrapLabelWidth(LABEL_WRAP_WIDTH,
                                    MEMBER_TO_PROMOTE + daysNeeded + " days"));
                        }
                    }
                    rightPanel.add(daysUntilPromotion);
                } else
                {
                    rightPanel.add(new JLabel(
                            SithClanUtil.wrapLabelWidth(LABEL_WRAP_WIDTH, MEMBER_TO_PROMOTE + MEMBER_NONE_NEEDED)));
                }
            }
        }

        rightPanel.add(new JLabel(
                SithClanUtil.wrapLabelWidth(LABEL_WRAP_WIDTH, MEMBER_JOINED + member.getMemberDateJoined())));

        rightPanel.add(new JLabel(SithClanUtil.wrapLabelWidth(LABEL_WRAP_WIDTH,
                MEMBER_TIME_IN_CLAN + calculateTimeInClan(member.getMemberDateJoined()))));

        String altName = member.getMemberAltName();
        if (altName != null && !altName.isBlank())
        {
            rightPanel.add(new JLabel(SithClanUtil.wrapLabelWidth(LABEL_WRAP_WIDTH, MEMBER_ALT + altName)));
        }

        JPanel memberAboutMePanel = new JPanel(new BorderLayout());
        memberAboutMePanel.setOpaque(false);
        memberAboutMePanel.setAlignmentX(Component.LEFT_ALIGNMENT);

        JEditorPane aboutMeText = new JEditorPane();
        aboutMeText.setContentType("text/html");
        aboutMeText.setEditable(false);
        aboutMeText.setFocusable(false);
        aboutMeText.setOpaque(false);
        aboutMeText.setFont(getFont().deriveFont(Font.ITALIC));
        aboutMeText.setAlignmentX(Component.LEFT_ALIGNMENT);
        aboutMeText.setBorder(BorderFactory.createEmptyBorder(0, 4, 2, 4));
        aboutMeText.setSize(ABOUT_ME_WIDTH, Short.MAX_VALUE);

        memberAboutMePanel.add(aboutMeText, BorderLayout.CENTER);

        // get current about me
        final String nameForFetch = member.getMemberName();
        if (aboutMeCache != null)
        {
            String aboutMe = aboutMeCache.get(nameForFetch.toLowerCase());
            if (aboutMe != null && !aboutMe.isBlank())
            {
                aboutMeText.setText(SithClanUtil.convertLinks(aboutMe));
            }
        }

        // open links
        aboutMeText.addHyperlinkListener(e ->
        {
            if (e.getEventType() != HyperlinkEvent.EventType.ACTIVATED)
            {
                return;
            }

            URL url = e.getURL();
            if (url == null || !url.getProtocol().startsWith("http"))
            {
                showErrorMessage(LINK_BLOCKED);
                return;
            }

            String uri = url.toString();
            int choice = JOptionPane.showConfirmDialog(SwingUtilities.getWindowAncestor(this),
                    BROWSER_CONFIRMATION + uri, BROWSER_POPUP_TITLE, JOptionPane.YES_NO_OPTION);

            if (choice == JOptionPane.YES_OPTION)
            {
                LinkBrowser.browse(uri);
            }
        });

        memberInfo.add(rightPanel);
        memberCard.add(memberInfo);
        memberCard.add(Box.createRigidArea(new Dimension(0, 5)));
        memberCard.add(memberAboutMePanel);
        memberCard.setMaximumSize(new Dimension(PluginPanel.PANEL_WIDTH, memberCard.getPreferredSize().height));

        return memberCard;
    }

    /**
     * MISC FUNCTIONS
     */

    /**
     * Helper method to create buttons
     * 
     * @param buttonText
     *                       String button text
     * @return JButton created button
     */
    private JButton createButton(String buttonText)
    {
        JButton button = new JButton(buttonText);
        button.setAlignmentX(Component.CENTER_ALIGNMENT);
        button.setMaximumSize(new Dimension(Short.MAX_VALUE, button.getPreferredSize().height));
        return button;
    }

    /**
     * Convert roster date into user local time
     * 
     * @param time
     *                 ZonedDateTime roster date
     */
    private void updateRosterDateLabel(ZonedDateTime time)
    {
        if (time == null)
        {
            rosterDateLabel.setText("");
            return;
        }
        ZonedDateTime timeStamp = time
                .withZoneSameInstant(ZoneId.systemDefault());
        rosterDateLabel
                .setText(ROSTER_DATE_PREFIX + timeStamp.format(SithClanConstants.DATE_FORMATTER));
    }

    /**
     * Search for member, directed from right-click menu
     * 
     * @param username
     *                     String player username
     */
    public void searchMemberFromMenu(String username)
    {
        executor.submit(() ->
        {
            // get roster if needed
            fetchRosterIfNeeded();
            fetchAboutMeCacheIfNeeded();

            SithClanMember member = memberRoster.getMemberByName(username);
            SwingUtilities.invokeLater(() ->
            {
                dismissAboutMePanel();

                // if member does not exist
                if (member == null)
                {
                    showErrorMessage(MEMBER_DOES_NOT_EXIST);
                } else
                {
                    searchMemberTextField.setText(username);
                    updateRosterDateLabel(memberRoster.getDateRosterPosted());
                    displaySingleMember(member);
                }
            });
        });
    }

    /**
     * Fetches roster if not currently saved to memory
     * Rate limiting 5 minutes
     */
    private void fetchRosterIfNeeded()
    {
        if (memberRoster.getRoster().isEmpty())
        {
            int status = memberRoster.parseRosterFromGet();

            if (status != SithClanConstants.STATUS_OK)
            {
                SwingUtilities.invokeLater(() -> handleRosterStatus(status));
                return;
            }
        }
    }

    /**
     * Set visibility of about me button
     */
    public void refreshAboutMeButton()
    {
        SwingUtilities.invokeLater(() -> editAboutMeButton.setVisible(state.getPlayerName() != null));
    }

    /**
     * Fetch members about me from database
     * 
     * @param memberName
     *                       String member username
     * @return String members about me info
     */
    private String fetchAboutMe(String memberName)
    {
        String uri = SithClanConstants.MEMBER_SINGLE_ABOUT_ME_URI + memberName;
        String response = SithClanUtil.sendGetRequest(httpClient, uri);
        if (response == null)
        {
            return null;
        }

        JsonObject json = gson.fromJson(response, JsonObject.class);
        if (json == null || !json.has("aboutMe"))
        {
            return null;
        }

        return json.get("aboutMe").getAsString();
    }

    /**
     * Post member about me
     * 
     * @param memberName
     *                        String member username
     * @param aboutMeText
     *                        String member about me info
     * @return boolean if response submitted successfully
     */
    private boolean submitAboutMe(String memberName, String aboutMeText)
    {
        String uri = SithClanConstants.MEMBER_SINGLE_ABOUT_ME_URI + memberName;

        JsonObject body = new JsonObject();
        body.addProperty("aboutMe", aboutMeText);
        body.addProperty("submittedName", memberName);
        String jsonBody = body.toString();

        String response = SithClanUtil.sendPutRequest(httpClient, "", jsonBody, uri);
        return response != null;
    }

    /**
     * Handle the returned status of the roster
     * 
     * @param status
     *                   int status code
     */
    private void handleRosterStatus(int status)
    {
        switch (status)
        {
            case SithClanConstants.STATUS_RATE_LIMITED:
                log.warn("Roster fetch rate limited");
                statusLabel.setForeground(ColorScheme.BRAND_ORANGE);
                statusLabel.setText(RATE_LIMITED_WARNING);
                SithClanUtil.statusTimer(statusLabel);
                break;
            case SithClanConstants.STATUS_NOT_FOUND:
                log.error("Roster fetch failed with status: {}", status);
                statusLabel.setForeground(ColorScheme.BRAND_ORANGE);
                statusLabel.setText(ROSTER_UNOBTAINABLE_WARNING);
                SithClanUtil.statusTimer(statusLabel);
                break;
            default:
                break;
        }
    }

    /**
     * Show error message on status panel
     * 
     * @param errorMessage
     *                         String error message to display
     */
    private void showErrorMessage(String errorMessage)
    {
        statusLabel.setForeground(ColorScheme.BRAND_ORANGE);
        statusLabel.setText(errorMessage);
        SithClanUtil.statusTimer(statusLabel);
    }

    /**
     * Dismiss about me panel if open
     */
    private void dismissAboutMePanel()
    {
        aboutMePanel.setVisible(false);
        membersAreaLabel.setVisible(true);
        membersAreaScrollPane.setVisible(true);
    }

    /**
     * Fetches about me map from database containing all members
     */
    private void fetchAboutMeCacheIfNeeded()
    {
        // cache already loaded
        if (aboutMeCache != null)
        {
            return;
        }

        String response = SithClanUtil.sendGetRequest(httpClient,
                SithClanConstants.MEMBER_ALL_ABOUT_ME_URI);
        if (response == null)
        {
            aboutMeCache = new HashMap<>();
            return;
        }

        // parse JSON into member name and about me map
        JsonObject json = gson.fromJson(response, JsonObject.class);
        aboutMeCache = new HashMap<>();
        for (Map.Entry<String, JsonElement> entry : json.entrySet())
        {
            aboutMeCache.put(entry.getKey(), entry.getValue().getAsString());
        }
    }

    /**
     * Calculates how long member has been in clan
     * 
     * @param dateJoined
     *                       String date member joined clan
     * @return String formatted date string
     */
    private String calculateTimeInClan(String dateJoined)
    {
        if (dateJoined == null || dateJoined.isBlank())
        {
            return MEMBER_UNKNOWN;
        }

        try
        {
            // calc time in clan
            LocalDate joinedDate = LocalDate.parse(dateJoined, SithClanConstants.SHORT_DATE_FORMATTER);
            Period timeInClan = Period.between(joinedDate, LocalDate.now());

            int years = timeInClan.getYears();
            int months = timeInClan.getMonths();
            int days = timeInClan.getDays();

            // less than month in clan
            if (years == 0 && months == 0)
            {
                return days + (days == 1 ? " day" : " days");
            }

            StringBuilder timeInClanText = new StringBuilder();

            if (years > 0)
            {
                timeInClanText.append(years).append(years == 1 ? " year" : " years");
            }

            if (months > 0)
            {
                if (timeInClanText.length() > 0)
                {
                    timeInClanText.append(", ");
                }
                timeInClanText.append(months).append(months == 1 ? " month" : " months");
            }

            return timeInClanText.toString();
        } catch (Exception e)
        {
            log.error("Failed to parse member join date: {}", dateJoined, e);
            return MEMBER_UNKNOWN;
        }
    }
}
