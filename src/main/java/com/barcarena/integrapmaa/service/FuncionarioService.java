package com.barcarena.integrapmaa.service;

import com.barcarena.integrapmaa.dto.FuncionarioRespostaDTO;
import com.barcarena.integrapmaa.dto.FuncionarioResumoDTO;
import com.barcarena.integrapmaa.exception.RecursoNaoEncontradoException;
import com.barcarena.integrapmaa.exception.RegraNegocioException;
import com.barcarena.integrapmaa.mapper.FuncionarioMapper;
import com.barcarena.integrapmaa.model.Funcionario;
import com.barcarena.integrapmaa.model.enums.Papel;
import com.barcarena.integrapmaa.repository.FuncionarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * RF07 - Controle administrativo: conceder, editar e remover o acesso
 * de funcionarios.
 */
@Service
@RequiredArgsConstructor
public class FuncionarioService {

    private static final int TAMANHO_MINIMO_SENHA = 6;

    private final FuncionarioRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final FuncionarioMapper mapper;

    public List<Funcionario> listar() {
        return repository.findAllByOrderByNome();
    }

    @Transactional(readOnly = true)
    public List<FuncionarioRespostaDTO> listarDTO() {
        return repository.findAllByOrderByNome().stream()
                .map(mapper::toRespostaDTO)
                .toList();
    }

    /**
     * Opcoes minimas para selecao em formularios. Disponivel a qualquer usuario
     * autenticado, diferente do restante do modulo administrativo.
     */
    public List<FuncionarioResumoDTO> listarOpcoes() {
        return repository.findByAtivoTrueOrderByNome().stream()
                .map(f -> new FuncionarioResumoDTO(f.getId(), f.getNome(), f.getCargo()))
                .toList();
    }

    public Funcionario buscarPorId(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Funcionario nao encontrado: " + id));
    }

    /** Concede acesso: cria um novo funcionario com o papel informado. */
    @Transactional
    public Funcionario conceder(String nome, String cargo, String login, String senha, Papel papel) {
        if (login == null || login.isBlank()) {
            throw new RegraNegocioException("Informe o login do funcionario");
        }
        if (repository.existsByLogin(login)) {
            throw new RegraNegocioException("Ja existe um funcionario com o login " + login);
        }
        validarSenha(senha);

        return repository.save(Funcionario.builder()
                .nome(nome)
                .cargo(cargo)
                .login(login)
                .senha(passwordEncoder.encode(senha))
                .papel(papel == null ? Papel.FUNCIONARIO : papel)
                .ativo(true)
                .build());
    }

    @Transactional
    public FuncionarioRespostaDTO concederDTO(String nome, String cargo, String login, String senha, Papel papel) {
        return mapper.toRespostaDTO(conceder(nome, cargo, login, senha, papel));
    }

    /** Edita os dados e o nivel de acesso de um funcionario existente. */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Funcionario editar(Long id, String nome, String cargo, Papel papel, Long idSolicitante) {
        Funcionario funcionario = buscarParaAtualizacao(id);

        if (papel != null && papel != funcionario.getPapel()) {
            if (funcionario.getId().equals(idSolicitante)) {
                throw new RegraNegocioException(
                        "Voce nao pode alterar o proprio nivel de acesso");
            }
            garantirQueRestaAdministrador(funcionario, papel);
            funcionario.setPapel(papel);
            incrementarVersaoSessao(funcionario);
        }

        funcionario.setNome(nome);
        funcionario.setCargo(cargo);
        return repository.save(funcionario);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public FuncionarioRespostaDTO editarDTO(Long id, String nome, String cargo, Papel papel, Long idSolicitante) {
        return mapper.toRespostaDTO(editar(id, nome, cargo, papel, idSolicitante));
    }

    /** Remove ou restaura o acesso (exclusao logica). */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Funcionario alternarAtivo(Long id, Long idSolicitante) {
        Funcionario funcionario = buscarParaAtualizacao(id);

        if (funcionario.getId().equals(idSolicitante)) {
            throw new RegraNegocioException("Voce nao pode desativar o proprio usuario");
        }
        if (funcionario.isAtivo()) {
            garantirQueRestaAdministrador(funcionario, null);
        }

        funcionario.setAtivo(!funcionario.isAtivo());
        if (!funcionario.isAtivo()) {
            incrementarVersaoSessao(funcionario);
        }
        return repository.save(funcionario);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public FuncionarioRespostaDTO alternarAtivoDTO(Long id, Long idSolicitante) {
        return mapper.toRespostaDTO(alternarAtivo(id, idSolicitante));
    }

    @Transactional
    public void redefinirSenha(Long id, String novaSenha) {
        validarSenha(novaSenha);
        Funcionario funcionario = buscarParaAtualizacao(id);
        funcionario.setSenha(passwordEncoder.encode(novaSenha));
        incrementarVersaoSessao(funcionario);
        repository.save(funcionario);
    }

    @Transactional
    public void trocarSenha(Long id, String senhaAtual, String novaSenha) {
        Funcionario funcionario = repository.findByIdForUpdate(id)
                .orElseThrow(() -> new RegraNegocioException("Sessao invalida"));

        if (!passwordEncoder.matches(senhaAtual, funcionario.getSenha())) {
            throw new RegraNegocioException("Senha atual incorreta");
        }
        validarSenha(novaSenha);

        funcionario.setSenha(passwordEncoder.encode(novaSenha));
        incrementarVersaoSessao(funcionario);
        repository.save(funcionario);
    }

    @Transactional
    public void invalidarSessoes(Long id) {
        Funcionario funcionario = buscarParaAtualizacao(id);
        incrementarVersaoSessao(funcionario);
        repository.save(funcionario);
    }

    private void validarSenha(String senha) {
        if (senha == null || senha.length() < TAMANHO_MINIMO_SENHA) {
            throw new RegraNegocioException(
                    "A senha deve ter no minimo " + TAMANHO_MINIMO_SENHA + " caracteres");
        }
    }

    private Funcionario buscarParaAtualizacao(Long id) {
        return repository.findByIdForUpdate(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Funcionario nao encontrado: " + id));
    }

    private void incrementarVersaoSessao(Funcionario funcionario) {
        funcionario.setVersaoSessao(Math.incrementExact(funcionario.getVersaoSessao()));
    }

    /**
     * Impede que a ultima conta de administrador ativa seja rebaixada ou
     * desativada, o que deixaria o sistema sem quem administre o acesso.
     */
    private void garantirQueRestaAdministrador(Funcionario alvo, Papel novoPapel) {
        boolean perdeAdmin = alvo.isAtivo()
                && alvo.isAdministrador()
                && (novoPapel == null || novoPapel != Papel.ADMINISTRADOR);
        if (!perdeAdmin) return;

        repository.lockAdminAccountChanges()
                .orElseThrow(() -> new IllegalStateException(
                        "Nao foi possivel obter o bloqueio das alteracoes administrativas"));
        long administradoresAtivos = repository.countByPapelAndAtivoTrue(Papel.ADMINISTRADOR);
        if (administradoresAtivos <= 1) {
            throw new RegraNegocioException(
                    "Esta e a unica conta de administrador ativa. Promova outro funcionario antes.");
        }
    }
}
