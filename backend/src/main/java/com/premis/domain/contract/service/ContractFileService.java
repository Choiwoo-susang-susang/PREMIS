package com.premis.domain.contract.service;

/*
 * 1224_김주형_계약서 파일 첨부와 다운로드 생성
 */

import com.premis.domain.contract.dto.ContractFile;
import com.premis.domain.contract.dto.ContractFileResponse;
import com.premis.domain.contract.entity.Contract;
import com.premis.domain.contract.repository.ContractRepository;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import com.premis.global.storage.FileStorage;
import com.premis.global.storage.ScanFileType;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
@Transactional(readOnly = true)
public class ContractFileService {

    private static final String FOLDER = "contracts";

    private final ContractRepository contractRepository;
    private final FileStorage fileStorage;

    public ContractFileService(ContractRepository contractRepository, FileStorage fileStorage) {
        this.contractRepository = contractRepository;
        this.fileStorage = fileStorage;
    }

    // 이미 첨부한 파일이 있으면 새 파일로 바꾼다
    @Transactional
    public ContractFileResponse attachFile(Long contractId, byte[] content) {
        Contract contract = findContract(contractId);
        ScanFileType type = ScanFileType.detect(content)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_FILE_TYPE));

                String oldPath = contract.getContractFilePath();
                String newPath = fileStorage.save(FOLDER, type.getExtension(), content);
                cleanUpAfterSave(oldPath, newPath);
                contract.changeContractFile(newPath);
                return new ContractFileResponse(contractId, fileName(contractId, type), content.length);
    }

    public ContractFile getFile(Long contractId) {
        String path = findContract(contractId).getContractFilePath();
        if (path == null) {
            throw new BusinessException(ErrorCode.CONTRACT_FILE_NOT_FOUND);
        }
        Resource resource = fileStorage.load(path)
                .orElseThrow(() -> new BusinessException((ErrorCode.CONTRACT_FILE_NOT_FOUND)));
        ScanFileType type = ScanFileType.fromPath(path);
        return new ContractFile(fileName(contractId, type), type.getMediaType(),resource);
    }

    private Contract findContract(Long contractId) {
        return contractRepository.findById(contractId)
                .orElseThrow(() -> new BusinessException(ErrorCode.CONTRACT_NOT_FOUND));
    }

    private String fileName(Long contractId, ScanFileType type) {
        return "계약서_" + contractId + "." + type.getExtension();
    }

    // DB 저장에 성공하면 옛 파일을, 실패하면 새 파일을 지운다
    private void cleanUpAfterSave(String oldPath, String newPath) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status == STATUS_ROLLED_BACK) {
                    fileStorage.delete(newPath);
                } else if (status == STATUS_COMMITTED && oldPath != null) {
                    fileStorage.delete(oldPath);
                }
            }
        });
    }
}
