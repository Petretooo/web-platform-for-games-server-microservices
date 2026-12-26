package com.platform.hangman.service.alphabet;

import static java.util.Map.entry;

import com.platform.hangman.model.Symbol;
import com.platform.hangman.repository.symbol.SymbolDao;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The in-memory alphabet of every hangman game: each game owns its own copy of the A-to-Z letter
 * map, letters are marked used as they are tried, and the unused letters are listed from that map.
 *
 * <p>Known quirk (preserved on purpose): the alphabets live only in this bean's memory, so a
 * restart forgets which letters were tried; every game state that must survive is kept on the
 * game and symbol tables instead.
 */
@Service
@Transactional(readOnly = true)
public class AlphabetServiceImpl implements AlphabetService {

  /**
   * The master alphabet every game's copy starts from: every letter of A to Z, all unused.
   */
  private static final Map<Character, Boolean> ENTRY_ALPHABET =
      Map.ofEntries(
          entry('A', false),
          entry('B', false),
          entry('C', false),
          entry('D', false),
          entry('E', false),
          entry('F', false),
          entry('G', false),
          entry('H', false),
          entry('I', false),
          entry('J', false),
          entry('K', false),
          entry('L', false),
          entry('M', false),
          entry('N', false),
          entry('O', false),
          entry('P', false),
          entry('Q', false),
          entry('R', false),
          entry('S', false),
          entry('T', false),
          entry('U', false),
          entry('V', false),
          entry('W', false),
          entry('X', false),
          entry('Y', false),
          entry('Z', false));

  /**
   * The per-game alphabets, keyed by game id.
   */
  private final Map<String, Map<Character, Boolean>> gameAlphabet;

  /**
   * The data-access object saving the tried characters.
   */
  private final SymbolDao characterDao;

  /**
   * Constructs the service over the symbol DAO.
   *
   * @param characterDao the data-access object saving the tried characters
   */
  public AlphabetServiceImpl(SymbolDao characterDao) {

    this.characterDao = characterDao;
    // Shared across request threads (singleton service): concurrent map.
    this.gameAlphabet = new ConcurrentHashMap<>();
  }

  @Transactional
  @Override
  public void setGameAlphabet(String gameId) {

    Map<Character, Boolean> alphabet = new ConcurrentHashMap<>(ENTRY_ALPHABET);
    gameAlphabet.put(gameId, alphabet);
  }

  @Override
  public Map<Character, Boolean> getAlphabet(String gameId) {

    return gameAlphabet.get(gameId);
  }

  @Transactional
  @Override
  public void saveCharacter(String gameId, Symbol character) {

    characterDao.save(character);
    gameAlphabet.get(gameId).replace(character.getLetter(), true);
  }

  @Override
  public List<Character> getUnusedLetters(String gameId) {

    return gameAlphabet.get(gameId).entrySet().stream()
        .filter(e -> !e.getValue())
        .map(Map.Entry::getKey)
        .collect(Collectors.toList());
  }

  @Override
  public List<Character> getUnusedLetters(String gameId, Set<Symbol> usedLetters) {

    boolean alphabetKnown = gameAlphabet.containsKey(gameId);
    if (alphabetKnown) {
      return getUnusedLetters(gameId);
    }

    setGameAlphabet(gameId);
    for (Symbol letter : usedLetters) {
      saveCharacter(gameId, letter);
    }

    return getUnusedLetters(gameId);
  }

  @Transactional
  @Override
  public void saveCharacterWithUsedLetters(
      String gameId, Symbol character, Set<Symbol> usedLetters) {

    getUnusedLetters(gameId, usedLetters);
    saveCharacter(gameId, character);
  }
}
