package com.smartteach.live;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.smartteach.BackendApplication;
import com.smartteach.IntegrationTest;
import com.smartteach.TestMailConfiguration;
import java.lang.reflect.Type;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.data.redis.autoconfigure.DataRedisConnectionDetails;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.messaging.converter.JacksonJsonMessageConverter;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.simp.broker.SimpleBrokerMessageHandler;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.web.client.RestClient;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

/**
 * Two backend instances (two Spring contexts) on one PostgreSQL and one Redis, like two
 * containers behind a load balancer: the teacher and the players may each land on either one.
 */
class LiveMultiInstanceIntegrationTest extends IntegrationTest {

    private static final String QUIZ = """
            {"title": "Hai máy chủ", "questions": [
              {"kind": "single", "prompt": "Thủ đô của Việt Nam?",
               "options": [{"label": "Hà Nội", "correct": true}, {"label": "Huế", "correct": false}]},
              {"kind": "true_false", "prompt": "Huế ở miền Trung?",
               "options": [{"label": "Đúng", "correct": true}, {"label": "Sai", "correct": false}]}
            ]}""";
    private static final int PLAYERS = 30;

    /** Started once and shared by the tests of this class, like the main test context. */
    private static ConfigurableApplicationContext instanceB;

    @LocalServerPort
    int portA;

    @Autowired
    ApplicationContext instanceA;

    @Autowired
    StringRedisTemplate redis;

    private final WebSocketStompClient stompClient = new WebSocketStompClient(new StandardWebSocketClient());
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private RestClient httpA;
    private RestClient httpB;

    @BeforeEach
    void startSecondInstance() {
        if (instanceB == null) {
            instanceB = new SpringApplicationBuilder(BackendApplication.class, TestMailConfiguration.class)
                    .profiles("test")
                    .run(sameServicesAs(instanceA));
        }
        httpA = RestClient.create("http://localhost:" + portA);
        httpB = RestClient.create("http://localhost:" + portOf(instanceB));
        stompClient.setMessageConverter(new JacksonJsonMessageConverter());
    }

    @AfterEach
    void stopClients() {
        stompClient.stop();
        executor.shutdownNow();
    }

    @AfterAll
    static void stopSecondInstance() {
        if (instanceB != null) {
            instanceB.close();
        }
    }

    @Test
    void playersOnBothInstancesPlayInTheSameRoom() throws Exception {
        String teacher = signUpTeacher();
        String pin = createRoom(teacher);
        BlockingQueue<Map<?, ?>> pushedByA = subscribe(instanceA, portA, pin);
        BlockingQueue<Map<?, ?>> pushedByB = subscribe(instanceB, portOf(instanceB), pin);

        // 30 players join at the same moment, half through each instance: no join may be lost.
        List<String> tokens = inParallel(i -> join(i % 2 == 0 ? httpA : httpB, pin, "Player " + i));
        Map<?, ?> lobby = awaitState(pushedByB, s -> playerCount(s) == PLAYERS);
        assertThat(awaitState(pushedByA, s -> playerCount(s) == PLAYERS)).isEqualTo(lobby);

        // The teacher's click goes to B, the room was created on A.
        httpB.post().uri("/api/live/{pin}/next", pin).header(HttpHeaders.AUTHORIZATION, teacher)
                .retrieve().toBodilessEntity();

        // Everyone answers at once, again through both instances. Even players pick the right option.
        inParallel(i -> {
            (i % 2 == 0 ? httpB : httpA).post().uri("/api/public/live/{pin}/answers", pin)
                    .header("X-Player-Token", tokens.get(i))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body("{\"position\": 0, \"answer\": %d}".formatted(i % 2))
                    .retrieve().toBodilessEntity();
            return null;
        });

        // The last answer reveals the question; both instances push the same final state.
        Map<?, ?> reveal = awaitState(pushedByA, s -> "reveal".equals(s.get("status")));
        assertThat(awaitState(pushedByB, s -> "reveal".equals(s.get("status")))).isEqualTo(reveal);
        assertThat(JsonPath.<List<Integer>>read(reveal, "$.question.reveal.optionCounts")).containsExactly(15, 15);
        assertThat(JsonPath.<Integer>read(reveal, "$.answeredCount")).isEqualTo(PLAYERS);
    }

    @Test
    void aQuestionIsClosedOnceWhenItsTimeIsUp() throws Exception {
        String teacher = signUpTeacher();
        String pin = createRoom(teacher);
        String token = join(httpB, pin, "An");
        BlockingQueue<Map<?, ?>> pushedByA = subscribe(instanceA, portA, pin);
        BlockingQueue<Map<?, ?>> pushedByB = subscribe(instanceB, portOf(instanceB), pin);
        perform(teacher, post("/api/live/" + pin + "/next")).andExpect(status().isOk());
        Map<?, ?> question = awaitState(pushedByA, s -> "question".equals(s.get("status")));
        int version = JsonPath.read(question, "$.version");

        // Instead of waiting 20 s: move the deadline into the past. The timers of both
        // instances see it within half a second, but only one may close the question.
        redis.opsForZSet().add("live:deadlines", pin + ":0", 0);

        for (BlockingQueue<Map<?, ?>> pushed : List.of(pushedByA, pushedByB)) {
            Map<?, ?> reveal = awaitState(pushed, s -> "reveal".equals(s.get("status")));
            assertThat(JsonPath.<Integer>read(reveal, "$.version")).isEqualTo(version + 1);
            assertThat(pushed.poll(1, TimeUnit.SECONDS)).as("no second close").isNull();
        }
        // Too late now: the question is closed for every instance.
        int lateAnswer = httpA.post().uri("/api/public/live/{pin}/answers", pin).header("X-Player-Token", token)
                .contentType(MediaType.APPLICATION_JSON).body("{\"position\": 0, \"answer\": 0}")
                .exchange((request, response) -> response.getStatusCode().value());
        assertThat(lateAnswer).isEqualTo(409);
    }

    /**
     * The second instance uses the containers of the first one instead of starting its own.
     * Command-line arguments, because they win over application.yml (builder properties do not).
     */
    private static String[] sameServicesAs(ApplicationContext context) {
        JdbcConnectionDetails db = context.getBean(JdbcConnectionDetails.class);
        DataRedisConnectionDetails.Standalone redis = context.getBean(DataRedisConnectionDetails.class).getStandalone();
        Environment env = context.getEnvironment();
        Map<String, Object> properties = new HashMap<>();
        properties.put("server.port", 0);
        properties.put("spring.datasource.url", db.getJdbcUrl());
        properties.put("spring.datasource.username", db.getUsername());
        properties.put("spring.datasource.password", db.getPassword());
        properties.put("spring.data.redis.url", "redis://%s:%d".formatted(redis.getHost(), redis.getPort()));
        for (String key : List.of("endpoint", "region", "bucket", "access-key", "secret-key", "create-bucket")) {
            properties.put("app.storage." + key, env.getRequiredProperty("app.storage." + key));
        }
        return properties.entrySet().stream().map(e -> "--" + e.getKey() + "=" + e.getValue()).toArray(String[]::new);
    }

    private static int portOf(ApplicationContext context) {
        return context.getEnvironment().getRequiredProperty("local.server.port", Integer.class);
    }

    private interface Call<T> {
        T run(int i) throws Exception;
    }

    private <T> List<T> inParallel(Call<T> call) throws Exception {
        List<Future<T>> futures = IntStream.range(0, PLAYERS)
                .mapToObj(i -> executor.submit(() -> call.run(i)))
                .toList();
        List<T> results = new ArrayList<>();
        for (Future<T> future : futures) {
            results.add(future.get(30, TimeUnit.SECONDS));
        }
        return results;
    }

    private String createRoom(String teacher) throws Exception {
        String quiz = perform(teacher, post("/api/quizzes"), QUIZ)
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String room = perform(teacher, post("/api/live"), "{\"quizId\": %d}".formatted(
                        ((Number) JsonPath.read(quiz, "$.id")).longValue()))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(room, "$.pin");
    }

    private static String join(RestClient http, String pin, String nickname) {
        String json = http.post().uri("/api/public/live/{pin}/players", pin)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"nickname\": \"%s\"}".formatted(nickname))
                .retrieve().body(String.class);
        return JsonPath.read(json, "$.token");
    }

    private BlockingQueue<Map<?, ?>> subscribe(ApplicationContext instance, int port, String pin) throws Exception {
        BlockingQueue<Map<?, ?>> states = new LinkedBlockingQueue<>();
        stompClient.connectAsync("ws://localhost:" + port + "/ws", new StompSessionHandlerAdapter() { })
                .get(5, TimeUnit.SECONDS)
                .subscribe("/topic/live/" + pin, new StompFrameHandler() {
                    @Override
                    public Type getPayloadType(StompHeaders headers) {
                        return Map.class;
                    }

                    @Override
                    public void handleFrame(StompHeaders headers, Object payload) {
                        states.add((Map<?, ?>) payload);
                    }
                });
        awaitSubscriber(instance.getBean(SimpleBrokerMessageHandler.class), "/topic/live/" + pin);
        return states;
    }

    /** Subscriptions are registered asynchronously; wait until the broker knows about ours. */
    private static void awaitSubscriber(SimpleBrokerMessageHandler broker, String destination)
            throws InterruptedException {
        SimpMessageHeaderAccessor headers = SimpMessageHeaderAccessor.create(SimpMessageType.MESSAGE);
        headers.setDestination(destination);
        var probe = MessageBuilder.createMessage(new byte[0], headers.getMessageHeaders());
        long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        while (broker.getSubscriptionRegistry().findSubscriptions(probe).isEmpty()) {
            assertThat(System.nanoTime()).as("subscription registered").isLessThan(deadline);
            Thread.sleep(20);
        }
    }

    /** Skips older states until one matches; states arrive in the order they were saved. */
    private static Map<?, ?> awaitState(BlockingQueue<Map<?, ?>> states, Predicate<Map<?, ?>> wanted)
            throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(10).toNanos();
        while (true) {
            Map<?, ?> state = states.poll(deadline - System.nanoTime(), TimeUnit.NANOSECONDS);
            assertThat(state).as("pushed state").isNotNull();
            if (wanted.test(state)) {
                return state;
            }
        }
    }

    private static int playerCount(Map<?, ?> state) {
        return ((List<?>) state.get("players")).size();
    }
}
