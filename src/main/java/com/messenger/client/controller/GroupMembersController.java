
package com.messenger.client.controller;

import com.messenger.client.model.ChatMemberResponse;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;

public class GroupMembersController {

    @FXML private Label groupNameLabel;
    @FXML private Label membersCountLabel;
    @FXML private ListView<ChatMemberResponse> membersList;

    public void setData(String groupName, List<ChatMemberResponse> members) {
        groupNameLabel.setText(groupName);
        membersCountLabel.setText(getMembersCountText(members.size()));
        membersList.setItems(
                FXCollections.observableArrayList(members)
        );
    }

    @FXML
    public void initialize() {
        membersList.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(ChatMemberResponse member, boolean empty) {
                super.updateItem(member, empty);

                if (empty || member == null) {
                    setGraphic(null);
                    setText(null);
                    return;
                }

                String username = member.getUsername() == null
                        ? "Пользователь"
                        : member.getUsername();

                String letter = username.isEmpty()
                        ? "?"
                        : username.substring(0, 1).toUpperCase();

                Label avatar = new Label(letter);
                avatar.getStyleClass().add("member-avatar");

                Label name = new Label(username);
                name.getStyleClass().add("member-name");

                Label role = new Label("Участник");
                role.getStyleClass().add("member-role");

                VBox info = new VBox(4, name, role);

                Region spacer = new Region();
                HBox.setHgrow(spacer, javafx.scene.layout.Priority.ALWAYS);

                HBox row = new HBox(13, avatar, info, spacer);
                row.setAlignment(Pos.CENTER_LEFT);
                row.setPadding(new Insets(9, 12, 9, 12));

                setGraphic(row);
                setText(null);
            }
        });
    }

    private String getMembersCountText(int count) {
        int lastTwo = count % 100;

        if (lastTwo >= 11 && lastTwo <= 14) {
            return count + " участников";
        }

        int last = count % 10;

        if (last == 1) return count + " участник";
        if (last >= 2 && last <= 4) return count + " участника";

        return count + " участников";
    }
}
