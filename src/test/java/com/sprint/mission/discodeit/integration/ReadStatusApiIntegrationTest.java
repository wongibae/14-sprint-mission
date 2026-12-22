package com.sprint.mission.discodeit.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import tools.jackson.databind.ObjectMapper;
import com.sprint.mission.discodeit.dto.data.ChannelDto;
import com.sprint.mission.discodeit.dto.data.ReadStatusDto;
import com.sprint.mission.discodeit.dto.data.UserDto;
import com.sprint.mission.discodeit.dto.request.PublicChannelCreateRequest;
import com.sprint.mission.discodeit.dto.request.ReadStatusCreateRequest;
import com.sprint.mission.discodeit.dto.request.ReadStatusUpdateRequest;
import com.sprint.mission.discodeit.dto.request.UserCreateRequest;
import com.sprint.mission.discodeit.security.DiscodeitUserDetails;
import com.sprint.mission.discodeit.service.ChannelService;
import com.sprint.mission.discodeit.service.ReadStatusService;
import com.sprint.mission.discodeit.service.UserService;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.test.context.support.WithMockUser;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ReadStatusApiIntegrationTest {

  @Autowired
  private MockMvc mockMvc;

  @Autowired
  private ObjectMapper objectMapper;

  @Autowired
  private ReadStatusService readStatusService;

  @Autowired
  private UserService userService;

  @Autowired
  private ChannelService channelService;

  @Test
  @WithMockUser(roles = "CHANNEL_MANAGER")
  @DisplayName("읽음 상태 생성 API 통합 테스트")
  void createReadStatus_Success() throws Exception {
    // Given
    // 테스트 사용자 생성
    UserCreateRequest userRequest = new UserCreateRequest(
        "readstatususer",
        "readstatus@example.com",
        "Password1!"
    );
    UserDto user = userService.create(userRequest, Optional.empty());

    // 공개 채널 생성
    PublicChannelCreateRequest channelRequest = new PublicChannelCreateRequest(
        "읽음 상태 테스트 채널",
        "읽음 상태 테스트 채널 설명입니다."
    );
    ChannelDto channel = channelService.create(channelRequest);

    // 읽음 상태 생성 요청
    Instant lastReadAt = Instant.now();
    ReadStatusCreateRequest createRequest = new ReadStatusCreateRequest(
        channel.id(),
        lastReadAt
    );

    String requestBody = objectMapper.writeValueAsString(createRequest);

    // When & Then
    mockMvc.perform(post("/api/readStatuses")
            .contentType(MediaType.APPLICATION_JSON)
            .content(requestBody)
            .with(csrf())
            .with(user(new DiscodeitUserDetails(user, "Password1!"))))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.id", notNullValue()))
        .andExpect(jsonPath("$.userId", is(user.id().toString())))
        .andExpect(jsonPath("$.channelId", is(channel.id().toString())))
        .andExpect(jsonPath("$.lastReadAt", is(lastReadAt.toString())));
  }

  @Test
  @WithMockUser(roles = "CHANNEL_MANAGER")
  @DisplayName("읽음 상태 생성 API 통합 테스트 - 요청에 다른 사용자의 userId를 넣어도 로그인한 사용자의 읽음 상태가 만들어진다")
  void createReadStatus_IgnoresUserIdInRequest() throws Exception {
    // Given
    UserDto attacker = userService.create(
        new UserCreateRequest("rsattacker", "rsattacker@example.com", "Password1!"), Optional.empty());
    UserDto victim = userService.create(
        new UserCreateRequest("rsvictim", "rsvictim@example.com", "Password1!"), Optional.empty());
    ChannelDto channel = channelService.create(
        new PublicChannelCreateRequest("사칭 테스트 채널", "사칭 테스트 채널 설명입니다."));

    String requestBody = objectMapper.writeValueAsString(Map.of(
        "userId", victim.id(),
        "channelId", channel.id(),
        "lastReadAt", Instant.now()
    ));

    // When & Then
    mockMvc.perform(post("/api/readStatuses")
            .contentType(MediaType.APPLICATION_JSON)
            .content(requestBody.getBytes(StandardCharsets.UTF_8))
            .with(csrf())
            .with(user(new DiscodeitUserDetails(attacker, "Password1!"))))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.userId", is(attacker.id().toString())));
  }

  @Test
  @WithMockUser(roles = "CHANNEL_MANAGER")
  @DisplayName("읽음 상태 생성 실패 API 통합 테스트 - 중복 생성")
  void createReadStatus_Failure_Duplicate() throws Exception {
    // Given
    // 테스트 사용자 생성
    UserCreateRequest userRequest = new UserCreateRequest(
        "duplicateuser",
        "duplicate@example.com",
        "Password1!"
    );
    UserDto user = userService.create(userRequest, Optional.empty());

    // 공개 채널 생성
    PublicChannelCreateRequest channelRequest = new PublicChannelCreateRequest(
        "중복 테스트 채널",
        "중복 테스트 채널 설명입니다."
    );
    ChannelDto channel = channelService.create(channelRequest);

    // 첫 번째 읽음 상태 생성 요청 (성공)
    Instant lastReadAt = Instant.now();
    ReadStatusCreateRequest firstCreateRequest = new ReadStatusCreateRequest(
        channel.id(),
        lastReadAt
    );

    String firstRequestBody = objectMapper.writeValueAsString(firstCreateRequest);
    mockMvc.perform(post("/api/readStatuses")
            .contentType(MediaType.APPLICATION_JSON)
            .content(firstRequestBody)
            .with(csrf())
            .with(user(new DiscodeitUserDetails(user, "Password1!"))))
        .andExpect(status().isCreated());

    // 두 번째 읽음 상태 생성 요청 (동일 사용자, 동일 채널) - 실패해야 함
    ReadStatusCreateRequest duplicateCreateRequest = new ReadStatusCreateRequest(
        channel.id(),
        Instant.now()
    );

    String duplicateRequestBody = objectMapper.writeValueAsString(duplicateCreateRequest);

    // When & Then
    mockMvc.perform(post("/api/readStatuses")
            .contentType(MediaType.APPLICATION_JSON)
            .content(duplicateRequestBody)
            .with(csrf())
            .with(user(new DiscodeitUserDetails(user, "Password1!"))))
        .andExpect(status().isConflict());
  }

  @Test
  @WithMockUser(roles = "CHANNEL_MANAGER")
  @DisplayName("읽음 상태 업데이트 API 통합 테스트")
  void updateReadStatus_Success() throws Exception {
    // Given
    // 테스트 사용자 생성
    UserCreateRequest userRequest = new UserCreateRequest(
        "updateuser",
        "update@example.com",
        "Password1!"
    );
    UserDto user = userService.create(userRequest, Optional.empty());

    // 공개 채널 생성
    PublicChannelCreateRequest channelRequest = new PublicChannelCreateRequest(
        "업데이트 테스트 채널",
        "업데이트 테스트 채널 설명입니다."
    );
    ChannelDto channel = channelService.create(channelRequest);

    // 읽음 상태 생성
    Instant initialLastReadAt = Instant.now().minusSeconds(3600); // 1시간 전
    ReadStatusCreateRequest createRequest = new ReadStatusCreateRequest(
        channel.id(),
        initialLastReadAt
    );

    ReadStatusDto createdReadStatus = readStatusService.create(user.id(), createRequest);
    UUID readStatusId = createdReadStatus.id();

    // 읽음 상태 업데이트 요청
    Instant newLastReadAt = Instant.now();
    ReadStatusUpdateRequest updateRequest = new ReadStatusUpdateRequest(
        newLastReadAt, null
    );

    String requestBody = objectMapper.writeValueAsString(updateRequest);

    // When & Then
    mockMvc.perform(patch("/api/readStatuses/{readStatusId}", readStatusId)
            .contentType(MediaType.APPLICATION_JSON)
            .content(requestBody)
            .with(csrf())
            .with(user(new DiscodeitUserDetails(user, "Password1!"))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id", is(readStatusId.toString())))
        .andExpect(jsonPath("$.userId", is(user.id().toString())))
        .andExpect(jsonPath("$.channelId", is(channel.id().toString())))
        .andExpect(jsonPath("$.lastReadAt", is(newLastReadAt.toString())));
  }

  @Test
  @WithMockUser(roles = "USER")
  @DisplayName("읽음 상태 업데이트 실패 API 통합 테스트 - 존재하지 않는 읽음 상태")
  void updateReadStatus_Failure_NotFound() throws Exception {
    // Given
    UserDto user = userService.create(
        new UserCreateRequest("notfounduser", "notfound@example.com", "Password1!"), Optional.empty());
    UUID nonExistentReadStatusId = UUID.randomUUID();

    ReadStatusUpdateRequest updateRequest = new ReadStatusUpdateRequest(
        Instant.now(), null
    );

    String requestBody = objectMapper.writeValueAsString(updateRequest);

    // When & Then
    mockMvc.perform(patch("/api/readStatuses/{readStatusId}", nonExistentReadStatusId)
            .contentType(MediaType.APPLICATION_JSON)
            .content(requestBody)
            .with(csrf())
            .with(user(new DiscodeitUserDetails(user, "Password1!"))))
        .andExpect(status().isNotFound());
  }

  @Test
  @WithMockUser(roles = "CHANNEL_MANAGER")
  @DisplayName("사용자별 읽음 상태 목록 조회 API 통합 테스트")
  void findAllReadStatusesByUserId_Success() throws Exception {
    // Given
    // 테스트 사용자 생성
    UserCreateRequest userRequest = new UserCreateRequest(
        "listuser",
        "list@example.com",
        "Password1!"
    );
    UserDto user = userService.create(userRequest, Optional.empty());

    // 여러 채널 생성
    PublicChannelCreateRequest channelRequest1 = new PublicChannelCreateRequest(
        "목록 테스트 채널 1",
        "목록 테스트 채널 설명입니다."
    );

    PublicChannelCreateRequest channelRequest2 = new PublicChannelCreateRequest(
        "목록 테스트 채널 2",
        "목록 테스트 채널 설명입니다."
    );

    ChannelDto channel1 = channelService.create(channelRequest1);
    ChannelDto channel2 = channelService.create(channelRequest2);

    // 각 채널에 대한 읽음 상태 생성
    ReadStatusCreateRequest createRequest1 = new ReadStatusCreateRequest(
        channel1.id(),
        Instant.now().minusSeconds(3600)
    );

    ReadStatusCreateRequest createRequest2 = new ReadStatusCreateRequest(
        channel2.id(),
        Instant.now()
    );

    readStatusService.create(user.id(), createRequest1);
    readStatusService.create(user.id(), createRequest2);

    // When & Then
    mockMvc.perform(get("/api/readStatuses")
            .param("userId", user.id().toString())
            .contentType(MediaType.APPLICATION_JSON)
            .with(user(new DiscodeitUserDetails(user, "Password1!"))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(2)))
        .andExpect(jsonPath("$[*].channelId",
            hasItems(channel1.id().toString(), channel2.id().toString())));
  }

  @Test
  @WithMockUser(roles = "CHANNEL_MANAGER")
  @DisplayName("읽음 상태 업데이트 실패 API 통합 테스트 - 다른 사용자의 읽음 상태")
  void updateReadStatus_Failure_OtherUser() throws Exception {
    // Given
    UserDto owner = userService.create(
        new UserCreateRequest("rsowner", "rsowner@example.com", "Password1!"), Optional.empty());
    UserDto other = userService.create(
        new UserCreateRequest("rsother", "rsother@example.com", "Password1!"), Optional.empty());
    ChannelDto channel = channelService.create(
        new PublicChannelCreateRequest("권한 테스트 채널", "권한 테스트 채널 설명입니다."));
    Instant lastReadAt = Instant.now().minusSeconds(3600);
    ReadStatusDto ownerReadStatus = readStatusService.create(
        owner.id(), new ReadStatusCreateRequest(channel.id(), lastReadAt));

    String requestBody = objectMapper.writeValueAsString(
        new ReadStatusUpdateRequest(Instant.now(), null));

    // When & Then
    mockMvc.perform(patch("/api/readStatuses/{readStatusId}", ownerReadStatus.id())
            .contentType(MediaType.APPLICATION_JSON)
            .content(requestBody)
            .with(csrf())
            .with(user(new DiscodeitUserDetails(other, "Password1!"))))
        .andExpect(status().isForbidden());

    assertThat(readStatusService.find(ownerReadStatus.id()).lastReadAt())
        .isEqualTo(lastReadAt);
  }

  @Test
  @DisplayName("사용자별 읽음 상태 목록 조회 실패 API 통합 테스트 - 다른 사용자의 목록")
  void findAllReadStatusesByUserId_Failure_OtherUser() throws Exception {
    // Given
    UserDto owner = userService.create(
        new UserCreateRequest("rslistowner", "rslistowner@example.com", "Password1!"), Optional.empty());
    UserDto other = userService.create(
        new UserCreateRequest("rslistother", "rslistother@example.com", "Password1!"), Optional.empty());

    // When & Then
    mockMvc.perform(get("/api/readStatuses")
            .param("userId", owner.id().toString())
            .with(user(new DiscodeitUserDetails(other, "Password1!"))))
        .andExpect(status().isForbidden());
  }
}
