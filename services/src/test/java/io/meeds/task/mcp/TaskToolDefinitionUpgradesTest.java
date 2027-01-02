/**
 * This file is part of the Meeds project (https://meeds.io/).
 *
 * Copyright (C) 2026 Meeds Association contact@meeds.io
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program; if not, write to the Free Software Foundation,
 * Inc., 51 Franklin Street, Fifth Floor, Boston, MA 02110-1301, USA.
 */
package io.meeds.task.mcp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.Test;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * The task add-on's {@code ai-tool-definition-upgrades.json}: an instance that
 * stored a tool's definition at an earlier start keeps it unless this file
 * lists that stored text's digest, so every definition of a changed tool the
 * add-on ever shipped is listed, and the shipped one never is (EXO-94250).
 * The digest is the one mcp-server's {@code McpToolUtils#definitionDigest}
 * computes: the SHA-256 of the description and the input schema as one
 * compact JSON object whose keys are sorted at every level.
 */
public class TaskToolDefinitionUpgradesTest {

  private static final JsonMapper          MAPPER                   = JsonMapper.builder().build();

  /** How many earlier definitions of each changed tool the history of every ref holds. */
  private static final Map<String, Integer> EARLIER_DEFINITIONS      = Map.ofEntries(Map.entry("list_tasks", 40),
                                                                            Map.entry("list_assigned_tasks", 17),
                                                                            Map.entry("list_projects", 7),
                                                                            Map.entry("list_project_activity_since", 1),
                                                                            Map.entry("search_tasks", 4),
                                                                            Map.entry("get_project_statistics", 1),
                                                                            Map.entry("get_task_by_id", 3),
                                                                            Map.entry("list_task_comments_by_id", 4),
                                                                            Map.entry("update_task_description", 3),
                                                                            Map.entry("update_task_status", 4),
                                                                            Map.entry("list_project_statuses", 3),
                                                                            Map.entry("delete_task_comment", 1),
                                                                            Map.entry("delete_project_label", 1));

  /**
   * The definitions of the two deletions shipped before they said what else
   * goes with a comment and a label (EXO-98516).
   */
  private static final Map<String, String>  DEFINITIONS_BEFORE_98516 =
                                                                    Map.of("delete_task_comment",
                                                                           "9faf200d5abfe2988edb703520228f9b58c3186ca430995373e07aa67dcc9666",
                                                                           "delete_project_label",
                                                                           "936cfa043623671e3f2d680c869209cd0fff1f085950bd05fb52de98ae800ada");

  /**
   * The definitions of the move and the column listing feature/rtd shipped
   * before the rule that a move never takes a column the user didn't name
   * (EXO-95105), the ones the integration rig of 29 November stored.
   */
  private static final Map<String, String>  DEFINITIONS_BEFORE_95105 =
                                                                    Map.of("update_task_status",
                                                                           "17de810a0882979e0e4579eae3b04e0d511bfab31043a7a1f04be2e583c9fe2a",
                                                                           "list_project_statuses",
                                                                           "4c33ca567c211b9a43579f66fd913ef6219c0a82c6e2030bdb536f5e4f706d64");

  /**
   * The definitions of the move and the column listing of EXO-95105's head,
   * before they say how to ask between columns sharing a name (EXO-95690),
   * the ones the integration rig of 30 November stored.
   */
  private static final Map<String, String>  DEFINITIONS_BEFORE_95690 =
                                                                    Map.of("update_task_status",
                                                                           "439d5a7b1648d53049839da2cb55252cd09e0ea311df867caa24362826286950",
                                                                           "list_project_statuses",
                                                                           "66c9b22178964f9c73e8db0cac48d6fc45d9ea3697954e80837cb1c4d11dfa89");

  /**
   * The definition of the column listing EXO-95690 first shipped, before each
   * column carried its label as the board shows it, the one the integration
   * rig of 30 November evening stored.
   */
  private static final Map<String, String>  DEFINITIONS_BEFORE_95690_LABELS =
                                                                    Map.of("list_project_statuses",
                                                                           "7feaab0ce1eddb89eb39bf1de4aeadd0cdd45ae8253b1b4403fa946e4768c7e7");

  /**
   * The definition of list_assigned_tasks EXO-97985 shipped, which told to
   * read every page, before the overview (EXO-98009).
   */
  private static final Map<String, String>  DEFINITIONS_BEFORE_98009 =
                                                                    Map.of("list_assigned_tasks",
                                                                           "ce32ed39f661cec6f57dca2467e8a33e239b93174a2a0ec1b961c9829b1e3f84");

  /**
   * The definition of list_tasks shipped before not_moved_for_working_days and
   * status_name (EXO-98510).
   */
  private static final Map<String, String>  DEFINITIONS_BEFORE_98510 =
                                                                    Map.of("list_tasks",
                                                                           "cf35e169007fb01bdb32aa27ec9401897441f15ff2e2bca444e992adca5d667e");

  /**
   * The definitions feature/rtd shipped before EXO-94250, which the
   * integration rig of 12 November stored.
   */
  private static final Map<String, String>  DEFINITIONS_BEFORE_94250 =
                                                                    Map.of("list_tasks",
                                                                           "f5710ba530526048c337add3dd8e0fe6a930b5dd6b7a750b25be6ddf3d5cb9ff",
                                                                           "list_assigned_tasks",
                                                                           "d946c744a74d7798c5679c7c83517449738a45c8937a5572b8ed9fad398f3884");

  /**
   * The definitions EXO-94250 ships, which an instance that ran it stored
   * before the priority filter (EXO-94284).
   */
  private static final Map<String, String>  DEFINITIONS_BEFORE_94284 =
                                                                    Map.of("list_tasks",
                                                                           "6aa906a39eeb3d9987fd8ce4b2ea6b4adbb0489b7cf2bef4ab859cf52ae16904",
                                                                           "list_assigned_tasks",
                                                                           "63166a4d5ab928e4fd49346cd11b0207907cf1e2de92268b3790d70e62f1c6e3");

  /**
   * The definition of list_projects feature/rtd shipped before managed_only,
   * the one an instance of that line stored.
   */
  private static final Map<String, String>  DEFINITIONS_BEFORE_MANAGED_ONLY =
                                                                           Map.of("list_projects",
                                                                                  "4a79343c507a0bed50fa489d47a63fe132cadd0b220ca2dc637417a5878aef73");

  /**
   * The definition of list_assigned_tasks feature/rtd shipped before the
   * relation of each task (EXO-94361).
   */
  private static final Map<String, String>  DEFINITIONS_BEFORE_RELATION     =
                                                                           Map.of("list_assigned_tasks",
                                                                                  "b184d4331d207cc11557d2a50596ca5a9f1ee9e178a8ad29a257188bcd309c63");

  /**
   * The definition every line shipped before list_project_activity_since was
   * capped (EXO-94377), the only one it ever had.
   */
  private static final Map<String, String>  DEFINITIONS_BEFORE_94377        =
                                                                           Map.of("list_project_activity_since",
                                                                                  "0648b6b3cc88c4567304a1730b8a9ac39b7f69a62acddd8c2aa2235831c15b04");

  /**
   * The definition of list_tasks feature/rtd shipped before the grouped
   * answer's board counts and summary (EXO-94360).
   */
  private static final Map<String, String>  DEFINITIONS_BEFORE_94360        =
                                                                           Map.of("list_tasks",
                                                                                  "2b53f023e39465e999c43f9d33f7ae28dc3e78340a9e53d79f9c5f8eee831642");

  /**
   * The definition of list_tasks the grouped answer's board counts shipped,
   * before group_by and managed_only (EXO-94360).
   */
  private static final Map<String, String>  DEFINITIONS_BEFORE_GROUP_BY     =
                                                                           Map.of("list_tasks",
                                                                                  "65f424bef5744953183b3f5b5702c359785b9f61feb3181bf129978227c42101");

  /**
   * The definition of list_tasks group_by and managed_only shipped, before the
   * managed boards' count and each board's overdue count (EXO-94360).
   */
  private static final Map<String, String>  DEFINITIONS_BEFORE_MANAGED_COUNT =
                                                                           Map.of("list_tasks",
                                                                                  "371786eaddec904bda16782a879d6b534c3f2b3758f2c6c3958743e3549857b0");

  /**
   * The definition of list_tasks the managed boards' count shipped, before
   * the managed boards' totals of idle boards and overdue tasks (EXO-94360).
   */
  private static final Map<String, String>  DEFINITIONS_BEFORE_MANAGED_TOTALS =
                                                                           Map.of("list_tasks",
                                                                                  "a18106fc429b813bf74b7f7a19f4d7d09473010b63fe31be57cdf15c554e4b1a");

  /**
   * The definition of search_tasks feature/rtd shipped before a word with a
   * digit was checked on each hit (EXO-94516).
   */
  private static final Map<String, String>  DEFINITIONS_BEFORE_94516        =
                                                                           Map.of("search_tasks",
                                                                                  "667ce69539c40342ce5c3a071eb2b86c286635d52709a1ffc2b66175b6648454");

  /**
   * The definitions feature/rtd shipped before completed_only and the
   * clauses that send a question about several boards to one grouped call
   * (EXO-94538).
   */
  private static final Map<String, String>  DEFINITIONS_BEFORE_94538      =
                                                                       Map.of("list_tasks",
                                                                              "5c51bdb7b610030c22eea0dc39847755d509899ee543f810ec71faecf71f7ccb",
                                                                              "list_projects",
                                                                              "785924f5fde2cc0979e51d260d133a8f9956ccb14d7404f5d847bd942d8ffb1b",
                                                                              "get_project_statistics",
                                                                              "c6c286f9618d8b69d5be10e8601627298c960e498a592527f10d568544a2f92c");

  /**
   * The definition of list_tasks feature/rtd shipped before unassigned_only
   * (EXO-94785).
   */
  private static final Map<String, String>  DEFINITIONS_BEFORE_94785      =
                                                                       Map.of("list_tasks",
                                                                              "67e5a178e9a2ddcf4cf711d29d272eed8215f517e3ce3ff51f2ba26c981e4824");

  /**
   * The definition of list_tasks unassigned_only shipped, before boards_only
   * (EXO-94747).
   */
  private static final Map<String, String>  DEFINITIONS_BEFORE_94747      =
                                                                       Map.of("list_tasks",
                                                                              "5ad3f91581eb564062c2fbd3c8e7296361bda996bb30364caa7949ae0ada9bbf");

  /**
   * The definition of search_tasks the EXO-94516 branch carried before its
   * last commit, which an instance built from an integration branch holding
   * it stored.
   */
  private static final Map<String, String>  DEFINITIONS_OF_94516_BRANCH   =
                                                                       Map.of("search_tasks",
                                                                              "69323fb78a650b8b1f46e9072f3847dbd77606f8c91c795c9d03f374f5687222");

  /**
   * The definition of list_task_comments_by_id EXO-94958 shipped before its
   * comments read as plain text (EXO-95049), which the integration rigs that
   * carried EXO-94958 stored.
   */
  private static final Map<String, String>  DEFINITIONS_BEFORE_95049      =
                                                                       Map.of("list_task_comments_by_id",
                                                                              "a07994a95ff0c02af1b3e933138f3ae9d2717e5352b052f44d9697e9c50bc126");

  /**
   * The definition of update_task_description EXO-94958 shipped before it
   * named the content links as the links it guards, which the integration
   * rigs that carried EXO-94958 stored.
   */
  private static final Map<String, String>  DEFINITIONS_BEFORE_CONTENT_LINKS =
                                                                       Map.of("update_task_description",
                                                                              "2d4e6244c08e3f9acdaaf60736812bbdcebc09fc7dc9b1640e053c4bbfe5b4b1");

  /**
   * The definition of list_tasks the integration branch of this change carried
   * before boards_only reached the no-assignee clause (EXO-94747), which an
   * instance built from that branch stored.
   */
  private static final Map<String, String>  DEFINITIONS_OF_94747_INTEGRATION =
                                                                       Map.of("list_tasks",
                                                                              "92963b2d9ae53804bd7b63eeeb2eaf4b55f0d1742bec8dd96cbf84499e7c6c23");

  /**
   * The definitions of list_tasks and list_projects the EXO-94538 branch
   * carried before its last commit, which an instance built from that branch
   * stored.
   */
  private static final Map<String, String>  DEFINITIONS_OF_94538_BRANCH   =
                                                                       Map.of("list_tasks",
                                                                              "8841a5a6e411461305c5fd811af9c91c2d60f4118fe3c9251a7fc6e5d2ca9e9c",
                                                                              "list_projects",
                                                                              "593326057821d9e0aef4b6c1015914cc7c27990da862d2e7c95c7931d482e858");

  /**
   * Each changed tool lists every earlier definition, those shipped before
   * EXO-94250, before EXO-94284, before managed_only, before the relation,
   * before EXO-94377, before EXO-94360, before group_by, before the managed
   * boards' count, before their totals, before EXO-94516, before EXO-94538,
   * before EXO-94785, before EXO-94747, the EXO-94516 and EXO-94538
   * branches' and this change's integration branch's included,
   * and not its shipped one, which an instance already holding it keeps
   * anyway. Mutants: a digest removed, the shipped digest added, a
   * tool's entry dropped.
   *
   * @throws Exception never
   */
  @Test
  public void eachChangedToolListsItsEarlierDefinitionsOnly() throws Exception { // NOSONAR
    Map<String, List<String>> replaced = replacedDefinitions();
    Map<String, String> shipped = shippedDigests();

    assertEquals(EARLIER_DEFINITIONS.keySet(), replaced.keySet());
    EARLIER_DEFINITIONS.forEach((name, count) -> {
      List<String> digests = replaced.get(name);
      assertEquals(name, count.intValue(), digests.size());
      assertEquals(name, count.intValue(), Set.copyOf(digests).size());
      for (Map<String, String> pinned : List.of(DEFINITIONS_BEFORE_94250,
                                                DEFINITIONS_BEFORE_94284,
                                                DEFINITIONS_BEFORE_MANAGED_ONLY,
                                                DEFINITIONS_BEFORE_RELATION,
                                                DEFINITIONS_BEFORE_94377,
                                                DEFINITIONS_BEFORE_94360,
                                                DEFINITIONS_BEFORE_GROUP_BY,
                                                DEFINITIONS_BEFORE_MANAGED_COUNT,
                                                DEFINITIONS_BEFORE_MANAGED_TOTALS,
                                                DEFINITIONS_BEFORE_94516,
                                                DEFINITIONS_BEFORE_94538,
                                                DEFINITIONS_BEFORE_94785,
                                                DEFINITIONS_OF_94538_BRANCH,
                                                DEFINITIONS_BEFORE_94747,
                                                DEFINITIONS_OF_94747_INTEGRATION,
                                                DEFINITIONS_OF_94516_BRANCH,
                                                DEFINITIONS_BEFORE_95049,
                                                DEFINITIONS_BEFORE_CONTENT_LINKS,
                                                DEFINITIONS_BEFORE_95105,
                                                DEFINITIONS_BEFORE_95690,
                                                DEFINITIONS_BEFORE_95690_LABELS,
                                                DEFINITIONS_BEFORE_98009,
                                                DEFINITIONS_BEFORE_98510,
                                                DEFINITIONS_BEFORE_98516)) {
        if (pinned.containsKey(name)) {
          assertTrue(name, digests.contains(pinned.get(name)));
        }
      }
      assertFalse(name + " lists its shipped definition", digests.contains(shipped.get(name)));
      digests.forEach(digest -> assertTrue(digest, digest.matches("[0-9a-f]{64}")));
    });
  }

  /**
   * The digest reads the definition, not its layout: the keys of the input
   * schema in another order give the same digest, as mcp-server's canonical
   * form does, and one more character of the description another. Mutant:
   * the keys left unsorted.
   *
   * @throws Exception never
   */
  @Test
  public void theDigestIsTheStoredDefinitionsOne() throws Exception { // NOSONAR
    String description = "List uncompleted tasks";
    JsonNode schema = MAPPER.readTree("{\"type\":\"object\",\"properties\":{\"b\":{\"type\":\"string\"},\"a\":{\"type\":\"integer\"}}}");
    JsonNode reordered = MAPPER.readTree("{\"properties\":{\"a\":{\"type\":\"integer\"},\"b\":{\"type\":\"string\"}},\"type\":\"object\"}");

    assertEquals(digest(description, schema), digest(description, reordered));
    assertFalse(digest(description, schema).equals(digest(description + ".", schema)));
  }

  /**
   * A move never takes a column the user didn't name (EXO-95105): the
   * definitions of the move and of the column listing both say to ask the
   * user which column is meant, and the listing's clause is scoped to a move,
   * so creating a task or reading a board is not steered by it. Mutants: the
   * clause dropped from either description; the listing's clause unscoped.
   *
   * @throws Exception never
   */
  @Test
  public void aMoveNeverTakesAColumnTheUserDidNotName() throws Exception { // NOSONAR
    Map<String, String> descriptions = new HashMap<>();
    for (JsonNode tool : read("ai-tool-definitions.json").path("tools")) {
      descriptions.put(tool.path("name").asString(), tool.path("description").asString());
    }

    String move = descriptions.get("update_task_status");
    assertTrue(move, move.contains("Never choose a column the user didn't name"));
    assertTrue(move, move.contains("list the board's columns and ask the user which one is meant"));
    String listing = descriptions.get("list_project_statuses");
    assertTrue(listing, listing.contains("To move a task, use the column the user named: when none of these has that name, "
        + "list them to the user and ask which one is meant; never choose one for them."));
  }

  /**
   * Columns sharing a name are told apart by their place (EXO-95690): the
   * move says to ask the user which one, by their place, and then to pass
   * the picked one's id; the listing says to tell them apart by their order.
   * Mutants: either clause dropped.
   *
   * @throws Exception never
   */
  @Test
  public void columnsSharingANameAreToldApartByTheirPlace() throws Exception { // NOSONAR
    Map<String, String> descriptions = new HashMap<>();
    for (JsonNode tool : read("ai-tool-definitions.json").path("tools")) {
      descriptions.put(tool.path("name").asString(), tool.path("description").asString());
    }

    String move = descriptions.get("update_task_status");
    assertTrue(move, move.contains("When several columns have that name, ask the user which one, telling them apart by their place on the board, "
        + "then pass the status_id of the one the user picks."));
    String listing = descriptions.get("list_project_statuses");
    assertTrue(listing, listing.contains("When several have that name, tell them apart by their place on the board"));
  }

  /**
   * What goes with a deletion is said before it is asked (EXO-98516): a
   * comment's answers, and the labels under a label. Mutant: either dropped.
   *
   * @throws Exception never
   */
  @Test
  public void aDeletionSaysWhatGoesWithIt() throws Exception { // NOSONAR
    Map<String, String> descriptions = new HashMap<>();
    for (JsonNode tool : read("ai-tool-definitions.json").path("tools")) {
      descriptions.put(tool.path("name").asString(), tool.path("description").asString());
    }

    assertTrue(descriptions.get("delete_task_comment").contains("with the answers it has"));
    assertTrue(descriptions.get("delete_project_label").contains("with the labels under it"));
  }

  /**
   * A column's name is the one the board shows (EXO-95690): the listing says
   * each column carries its label, that the user's name matches a label or a
   * stored name, and that two columns may show one label under different
   * names, so two « In Progress » columns stored as InProgress and
   * RequestInProgress are seen as sharing a name. Mutant: the clause dropped.
   *
   * @throws Exception never
   */
  @Test
  public void aColumnsNameIsTheLabelTheBoardShows() throws Exception { // NOSONAR
    Map<String, String> descriptions = new HashMap<>();
    for (JsonNode tool : read("ai-tool-definitions.json").path("tools")) {
      descriptions.put(tool.path("name").asString(), tool.path("description").asString());
    }

    String listing = descriptions.get("list_project_statuses");
    assertTrue(listing, listing.contains("each with its stored name and its label, the name the board shows the user: "
        + "a column has the name the user gave when its label or its name is that name, "
        + "and two columns may show the same label under different names"));
  }

  /**
   * A list longer than a page is summed up, not read page by page
   * (EXO-98009): the definition of list_assigned_tasks tells to answer from
   * the overview, and to page only for a user who asks for every task, twice
   * at most. Mutants: each clause dropped; the former paging rule put back.
   *
   * @throws Exception never
   */
  @Test
  public void aLongListIsSummedUpNotRead() throws Exception { // NOSONAR
    String description = null;
    for (JsonNode tool : read("ai-tool-definitions.json").path("tools")) {
      if ("list_assigned_tasks".equals(tool.path("name").asString())) {
        description = tool.path("description").asString();
      }
    }

    assertTrue(description, description.contains("count is the total. For the user's tasks, call with limit=100. When count is above the tasks returned"));
    assertTrue(description, description.contains("(overdue (open tasks only), this_week, next_week, later, none; "));
    assertTrue(description, description.contains("the answer adds overview: the tasks selected counted by due period"));
    assertTrue(description, description.contains("Then read no more pages: answer from count, assigned_count, coworker_count and overview"));
    assertTrue(description, description.contains("Only when the user asks for every task, call again with limit=100 and offset=next_offset, at most twice "
        + "(300 tasks in all), then say how many remain and offer to narrow down."));
    assertTrue(description, description.contains("name the most urgent among the tasks returned (or call once with overdue_only and limit 10), "
        + "and offer to narrow down by overdue_only, due_from and due_to, priority or relation."));
    assertFalse(description, description.contains("While has_more"));
  }

  /**
   * @return by tool name, the digests the upgrades file lists
   * @throws Exception when the file can't be read
   */
  private static Map<String, List<String>> replacedDefinitions() throws Exception {
    Map<String, List<String>> replaced = new HashMap<>();
    for (JsonNode tool : read("ai-tool-definition-upgrades.json").path("tools")) {
      List<String> digests = new ArrayList<>();
      tool.path("replaced_definitions").forEach(digest -> digests.add(digest.asString()));
      replaced.put(tool.path("name").asString(), digests);
    }
    return replaced;
  }

  /**
   * @return by tool name, the digest of the definition the add-on ships
   * @throws Exception when the file can't be read
   */
  private static Map<String, String> shippedDigests() throws Exception {
    Map<String, String> digests = new HashMap<>();
    for (JsonNode tool : read("ai-tool-definitions.json").path("tools")) {
      digests.put(tool.path("name").asString(), digest(tool.path("description").asString(), tool.path("input_schema")));
    }
    return digests;
  }

  /**
   * @param resource a resource of the add-on's classpath
   * @return its JSON tree
   * @throws Exception when it can't be read
   */
  private static JsonNode read(String resource) throws Exception {
    try (InputStream input = TaskMcpTool.class.getClassLoader().getResourceAsStream(resource)) {
      return MAPPER.readTree(input);
    }
  }

  /**
   * @param description a tool's description
   * @param inputSchema its input schema
   * @return the definition's digest, as mcp-server computes it
   * @throws Exception never
   */
  private static String digest(String description, JsonNode inputSchema) throws Exception {
    ObjectNode definition = MAPPER.createObjectNode();
    definition.put("description", description);
    definition.set("input_schema", inputSchema);
    byte[] hash = MessageDigest.getInstance("SHA-256")
                               .digest(MAPPER.writeValueAsString(withSortedKeys(definition)).getBytes(StandardCharsets.UTF_8));
    return HexFormat.of().formatHex(hash);
  }

  /**
   * @param node a JSON tree
   * @return a copy whose objects list their keys in sorted order at every
   *         level
   */
  private static JsonNode withSortedKeys(JsonNode node) {
    if (node.isObject()) {
      ObjectNode sorted = MAPPER.createObjectNode();
      List<Map.Entry<String, JsonNode>> properties = new ArrayList<>(node.properties());
      properties.sort(Map.Entry.comparingByKey());
      properties.forEach(property -> sorted.set(property.getKey(), withSortedKeys(property.getValue())));
      return sorted;
    } else if (node.isArray()) {
      ArrayNode array = MAPPER.createArrayNode();
      node.values().forEach(value -> array.add(withSortedKeys(value)));
      return array;
    } else {
      return node;
    }
  }

}
