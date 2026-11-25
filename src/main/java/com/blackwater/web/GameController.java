package com.blackwater.web;

import com.blackwater.engine.Action;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/games")
class GameController {
    record CreateRequest(Long seed, String mode) {}
    record RoomRequest(Integer room) {}

    private final GameService games;

    GameController(GameService games) {
        this.games = games;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    GameResponse create(@RequestBody(required = false) CreateRequest request) {
        return request == null ? games.create(null) : games.create(request.seed(), GameService.rules(request.mode()));
    }

    @GetMapping("/{id}")
    GameResponse get(@PathVariable("id") String id) {
        return games.get(id);
    }

    @PostMapping("/{id}/move")
    GameResponse move(@PathVariable("id") String id, @RequestBody RoomRequest request) {
        return games.apply(id, new Action.Move(room(request)));
    }

    @PostMapping("/{id}/ping")
    GameResponse ping(@PathVariable("id") String id) {
        return games.apply(id, new Action.Ping());
    }

    @PostMapping("/{id}/scan")
    GameResponse scan(@PathVariable("id") String id, @RequestBody RoomRequest request) {
        return games.apply(id, new Action.Scan(room(request)));
    }

    @PostMapping("/{id}/brace")
    GameResponse brace(@PathVariable("id") String id, @RequestBody RoomRequest request) {
        return games.apply(id, new Action.Brace(room(request)));
    }

    @PostMapping("/{id}/agent-step")
    AgentStepResponse agentStep(@PathVariable("id") String id) {
        return games.agentStep(id);
    }

    private static int room(RoomRequest request) {
        if (request.room() == null) throw new BadRequestException("room is required.");
        return request.room();
    }
}
