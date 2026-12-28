package com.barcarena.integrapmaa.service;

import com.barcarena.integrapmaa.dto.BeneficiarioAtualizacaoDTO;
import com.barcarena.integrapmaa.dto.BeneficiarioCriacaoDTO;
import com.barcarena.integrapmaa.dto.BeneficiarioRespostaDTO;
import com.barcarena.integrapmaa.exception.RecursoNaoEncontradoException;
import com.barcarena.integrapmaa.mapper.BeneficiarioMapper;
import com.barcarena.integrapmaa.model.Beneficiario;
import com.barcarena.integrapmaa.model.enums.FaixaEtaria;
import com.barcarena.integrapmaa.model.enums.TipoRefeicao;
import com.barcarena.integrapmaa.repository.BeneficiarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** RF02 - Cadastro de beneficiarios. */
@Service
@RequiredArgsConstructor
public class BeneficiarioService {

    private final BeneficiarioRepository repository;
    private final BeneficiarioMapper mapper;

    public List<Beneficiario> listarAtivos() {
        return repository.findByAtivoTrueOrderByNome();
    }

    @Transactional(readOnly = true)
    public List<BeneficiarioRespostaDTO> listarAtivosDTO() {
        return repository.findByAtivoTrueOrderByNome().stream()
                .map(mapper::toRespostaDTO)
                .toList();
    }

    public Beneficiario buscarPorId(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Beneficiario nao encontrado: " + id));
    }

    @Transactional(readOnly = true)
    public BeneficiarioRespostaDTO buscarPorIdDTO(Long id) {
        return mapper.toRespostaDTO(buscarPorId(id));
    }

    @Transactional
    public BeneficiarioRespostaDTO cadastrarDTO(BeneficiarioCriacaoDTO dados) {
        Beneficiario beneficiario = Beneficiario.builder()
                .nome(dados.nome())
                .responsavel(dados.responsavel())
                .email(dados.email())
                .telefone(dados.telefone())
                .endereco(mapper.toEndereco(dados.endereco()))
                .publicoAtendido(paraFaixas(dados.publicoAtendido()))
                .refeicoesOfertadas(paraRefeicoes(dados.refeicoesOfertadas()))
                .ativo(true)
                .build();
        return mapper.toRespostaDTO(repository.save(beneficiario));
    }

    @Transactional
    public BeneficiarioRespostaDTO editarDTO(Long id, BeneficiarioAtualizacaoDTO dados) {
        Beneficiario b = buscarPorId(id);
        b.setNome(dados.nome());
        b.setResponsavel(dados.responsavel());
        b.setEmail(dados.email());
        b.setTelefone(dados.telefone());
        b.setEndereco(mapper.toEndereco(dados.endereco()));
        b.setPublicoAtendido(paraFaixas(dados.publicoAtendido()));
        b.setRefeicoesOfertadas(paraRefeicoes(dados.refeicoesOfertadas()));
        return mapper.toRespostaDTO(repository.save(b));
    }

    private Set<FaixaEtaria> paraFaixas(Set<FaixaEtaria> valores) {
        return valores == null ? new LinkedHashSet<>() : new LinkedHashSet<>(valores);
    }

    private Set<TipoRefeicao> paraRefeicoes(Set<TipoRefeicao> valores) {
        return valores == null ? new LinkedHashSet<>() : new LinkedHashSet<>(valores);
    }

    @Transactional
    public void excluir(Long id) {
        Beneficiario b = buscarPorId(id);
        b.setAtivo(false);
        repository.save(b);
    }
}
