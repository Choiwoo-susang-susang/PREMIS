package com.premis.domain.masterlease.service;

/*
 * 1227_김주형_마스터리스 계약서 첨부와 다운로드 생성
 */

import com.premis.domain.approval.entity.ApprovalStatus;
import com.premis.domain.contract.dto.ContractFile;
import com.premis.domain.masterlease.dto.MasterLeaseFileResponse;
import com.premis.domain.masterlease.entity.MasterLease;
import com.premis.domain.masterlease.repository.MasterLeaseRepository;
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
public class MasterLeaseFileService {

    private static final String FOLDER = "master-leases";

    private final MasterLeaseRepository masterLeaseRepository;
    private final FileStorage fileStorage;

    public MasterLeaseFileService(MasterLeaseRepository masterLeaseRepository, FileStorage fileStorage) {
        this.masterLeaseRepository = masterLeaseRepository;
        this.fileStorage = fileStorage;
    }

    // 이미 첨부한 파일이 있으면 새 파일로 바꾼다. 기각된 건에는 첨부할 수 없다
    @Transactional
    public MasterLeaseFileResponse attachFile(Long masterLeaseId, byte[] content) {
        MasterLease lease = findMasterLease(masterLeaseId);
        if (lease.getApprovalStatus() == ApprovalStatus.DISMISSED) {
            throw new BusinessException(ErrorCode.MASTER_LEASE_DISMISSED);
        }
        ScanFileType type = ScanFileType.detect(content)
                .orElseThrow(() -> new BusinessException(ErrorCode.INVALID_FILE_TYPE));

        String oldPath = lease.getContractFilePath();
        String newPath = fileStorage.save(FOLDER, type.getExtension(), content);
        cleanUpAfterSave(oldPath, newPath);
        lease.changeContractFile(newPath);
        return new MasterLeaseFileResponse(masterLeaseId, fileName(masterLeaseId, type), content.length);
    }

    public ContractFile getFile(Long masterLeaseId) {
        String path = findMasterLease(masterLeaseId).getContractFilePath();
        if (path == null) {
            throw new BusinessException(ErrorCode.CONTRACT_FILE_NOT_FOUND);
        }
        Resource resource = fileStorage.load(path)
                .orElseThrow(() -> new BusinessException(ErrorCode.CONTRACT_FILE_NOT_FOUND));
        ScanFileType type = ScanFileType.fromPath(path);
        return new ContractFile(fileName(masterLeaseId, type), type.getMediaType(), resource);
    }

    private MasterLease findMasterLease(Long masterLeaseId) {
        return masterLeaseRepository.findById(masterLeaseId)
                .orElseThrow(() -> new BusinessException(ErrorCode.MASTER_LEASE_NOT_FOUND));
    }

    private String fileName(Long masterLeaseId, ScanFileType type) {
        return "마스터리스_계약서_" + masterLeaseId + "." + type.getExtension();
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
